package com.example.pettranslator.auth.admin

import com.example.pettranslator.network.AuroraApiConfig
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

interface AdminAuthRepository {
    suspend fun login(username: String, password: String): AdminAuthApiResult<AdminCredential>
    suspend fun me(accessToken: String): AdminAuthApiResult<AdminMeProfile>
    suspend fun logout(accessToken: String): AdminAuthApiResult<Unit>
}

data class AdminMeProfile(
    val username: String,
    val appCode: String,
    val role: String,
)

/**
 * Admin-only HTTP client. Does **not** use WeChat AccessTokenHolder —
 * Authorization is set explicitly per call with the admin token.
 */
class RemoteAdminAuthRepository(
    private val httpClient: OkHttpClient = defaultClient(),
) : AdminAuthRepository {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    override suspend fun login(
        username: String,
        password: String,
    ): AdminAuthApiResult<AdminCredential> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("username", username)
            .put("password", password)
            .toString()
            .toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url(url("login"))
            .post(body)
            .build()
        execute(request) { data ->
            val appCode = data.getString("appCode")
            if (appCode != AuroraApiConfig.APP_CODE) {
                throw AdminParseException(code = 40301, invalidSession = true)
            }
            val tokenType = data.getString("tokenType")
            require(tokenType == "Bearer")
            val token = data.getString("accessToken").trim()
            require(token.isNotEmpty() && token.none { it.isWhitespace() || it.isISOControl() })
            val expiresAt = Instant.parse(data.getString("expiresAt"))
            require(expiresAt.isAfter(Instant.now()))
            AdminCredential(
                accessToken = token,
                tokenType = tokenType,
                expiresAt = expiresAt,
                username = data.getString("username").ifBlank { username },
                appCode = appCode,
            )
        }
    }

    override suspend fun me(accessToken: String): AdminAuthApiResult<AdminMeProfile> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url("me"))
                .get()
                .header("Authorization", "Bearer $accessToken")
                .build()
            execute(request) { data ->
                val appCode = data.getString("appCode")
                if (appCode != AuroraApiConfig.APP_CODE) {
                    throw AdminParseException(code = 40301, invalidSession = true)
                }
                val username = data.getString("username")
                require(username.isNotBlank())
                AdminMeProfile(
                    username = username,
                    appCode = appCode,
                    role = data.optString("role"),
                )
            }
        }

    override suspend fun logout(accessToken: String): AdminAuthApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url("logout"))
                .post(ByteArray(0).toRequestBody(null))
                .header("Authorization", "Bearer $accessToken")
                .build()
            execute(request) { }
        }

    private fun <T> execute(request: Request, parse: (JSONObject) -> T): AdminAuthApiResult<T> {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 401) {
                    return AdminAuthApiResult.Failed(code = 40100, invalidSession = true)
                }
                val root = runCatching { raw.takeIf { it.isNotBlank() }?.let(::JSONObject) }.getOrNull()
                    ?: return AdminAuthApiResult.Failed(code = null, invalidSession = false)
                val code = root.optInt("code", -1)
                if (response.code !in 200..299 || code != 0) {
                    return AdminAuthApiResult.Failed(
                        code = code.takeIf { root.has("code") },
                        invalidSession = code in setOf(40100, 40101, 40102, 40300, 40301),
                    )
                }
                val data = root.opt("data")
                val payload = when (data) {
                    null, JSONObject.NULL -> JSONObject()
                    is JSONObject -> data
                    else -> JSONObject()
                }
                try {
                    AdminAuthApiResult.Ok(parse(payload))
                } catch (ex: AdminParseException) {
                    AdminAuthApiResult.Failed(code = ex.code, invalidSession = ex.invalidSession)
                } catch (_: Exception) {
                    AdminAuthApiResult.Failed(code = null, invalidSession = false)
                }
            }
        } catch (_: IOException) {
            AdminAuthApiResult.Failed(code = null, invalidSession = false)
        } catch (ex: AdminParseException) {
            AdminAuthApiResult.Failed(code = ex.code, invalidSession = ex.invalidSession)
        } catch (_: Exception) {
            AdminAuthApiResult.Failed(code = null, invalidSession = false)
        }
    }

    private fun url(path: String): String =
        AuroraApiConfig.BASE_URL.trimEnd('/') + "/auth/admin/" + path.trimStart('/')

    private class AdminParseException(
        val code: Int?,
        val invalidSession: Boolean,
    ) : Exception()

    companion object {
        fun defaultClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header(AuroraApiConfig.APP_CODE_HEADER, AuroraApiConfig.APP_CODE)
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .build()
    }
}
