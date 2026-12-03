package com.example.pettranslator.data.auth

import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.network.ApiException
import com.example.pettranslator.network.ApiJson
import com.example.pettranslator.network.AuroraHttpClient
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class RemoteAuthRepository(
    private val httpClient: OkHttpClient = AuroraHttpClient.client,
    private val tokenSource: () -> String? = { AccessTokenHolder.get() },
) : AuthRepository {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    override suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession =
        withContext(Dispatchers.IO) {
            val trimmed = code.trim()
            if (trimmed.isEmpty()) {
                return@withContext AuthActionResultWithSession.ServerError(40004, "code 不能为空")
            }
            try {
                val body = JSONObject().put("code", trimmed).toString()
                    .toRequestBody(jsonMedia)
                val request = Request.Builder()
                    .url(AuroraHttpClient.url("auth/wechat/login"))
                    .post(body)
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@use AuthActionResultWithSession.ServerError(
                            response.code,
                            safeMessage(raw, "HTTP ${response.code}"),
                        )
                    }
                    val data = ApiJson.requireSuccessData(raw) as? JSONObject
                        ?: return@use AuthActionResultWithSession.ServerError(-1, "响应 data 不是对象")
                    AuthActionResultWithSession.Success(parseLoginSession(data))
                }
            } catch (ex: IOException) {
                AuthActionResultWithSession.NetworkFailure(ex.message ?: "网络异常")
            } catch (ex: ApiException) {
                AuthActionResultWithSession.ServerError(ex.code, ex.message)
            } catch (ex: Exception) {
                AuthActionResultWithSession.ServerError(-1, ex.message ?: "解析失败")
            }
        }

    override suspend fun fetchMe(): AuthMeResult = withContext(Dispatchers.IO) {
        if (tokenSource()?.isNotBlank() != true) return@withContext AuthMeResult.NotLoggedIn
        try {
            val request = Request.Builder()
                .url(AuroraHttpClient.url("auth/me"))
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                when {
                    response.code == 401 -> AuthMeResult.Unauthorized(safeMessage(raw, "未授权"))
                    !response.isSuccessful -> AuthMeResult.ServerError(
                        response.code,
                        safeMessage(raw, "HTTP ${response.code}"),
                    )
                    else -> {
                        val data = ApiJson.requireSuccessData(raw) as? JSONObject
                            ?: return@use AuthMeResult.ServerError(-1, "响应 data 不是对象")
                        AuthMeResult.Success(
                            AuthUserProfile(
                                userId = data.getLong("userId"),
                                appCode = data.getString("appCode"),
                                status = data.getString("status"),
                            ),
                        )
                    }
                }
            }
        } catch (ex: IOException) {
            AuthMeResult.NetworkFailure(ex.message ?: "网络异常")
        } catch (ex: ApiException) {
            if (ex.code == 40100 || ex.code == 40101 || ex.code == 40102) {
                AuthMeResult.Unauthorized(ex.message)
            } else {
                AuthMeResult.ServerError(ex.code, ex.message)
            }
        } catch (ex: Exception) {
            AuthMeResult.ServerError(-1, ex.message ?: "解析失败")
        }
    }

    override suspend fun logout(): AuthActionResult = postAuthed("auth/logout")

    override suspend fun deleteAccount(): AuthActionResult = postAuthed("auth/account/delete")

    private suspend fun postAuthed(path: String): AuthActionResult = withContext(Dispatchers.IO) {
        if (tokenSource()?.isNotBlank() != true) return@withContext AuthActionResult.NotLoggedIn
        try {
            val request = Request.Builder()
                .url(AuroraHttpClient.url(path))
                .post(ByteArray(0).toRequestBody(null))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                when {
                    response.code == 401 -> AuthActionResult.Unauthorized(safeMessage(raw, "未授权"))
                    !response.isSuccessful -> AuthActionResult.ServerError(
                        response.code,
                        safeMessage(raw, "HTTP ${response.code}"),
                    )
                    else -> {
                        ApiJson.requireSuccessData(raw)
                        AuthActionResult.Success
                    }
                }
            }
        } catch (ex: IOException) {
            AuthActionResult.NetworkFailure(ex.message ?: "网络异常")
        } catch (ex: ApiException) {
            if (ex.code == 40100 || ex.code == 40101 || ex.code == 40102) {
                AuthActionResult.Unauthorized(ex.message)
            } else {
                AuthActionResult.ServerError(ex.code, ex.message)
            }
        } catch (ex: Exception) {
            AuthActionResult.ServerError(-1, ex.message ?: "解析失败")
        }
    }

    private fun parseLoginSession(json: JSONObject): AuthLoginSession {
        val token = json.getString("accessToken").trim()
        require(token.isNotEmpty()) { "accessToken empty" }
        return AuthLoginSession(
            accessToken = token,
            tokenType = json.optString("tokenType", "Bearer").ifBlank { "Bearer" },
            expiresAt = json.optionalInstant("expiresAt"),
            userId = json.getLong("userId"),
            appCode = json.getString("appCode"),
        )
    }

    private fun safeMessage(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        return runCatching {
            JSONObject(body).optString("message").ifBlank { fallback }
        }.getOrDefault(fallback)
    }

    private fun JSONObject.optionalInstant(key: String): Instant? {
        if (isNull(key)) return null
        val raw = optString(key, "")
        if (raw.isBlank()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }
}
