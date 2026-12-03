package com.example.pettranslator.data.membership

import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.network.ApiException
import com.example.pettranslator.network.ApiJson
import com.example.pettranslator.network.AuroraHttpClient
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class RemoteMembershipStatusRepository(
    private val httpClient: OkHttpClient = AuroraHttpClient.client,
    private val tokenSource: () -> String? = { AccessTokenHolder.get() },
) : MembershipStatusRepository {

    override suspend fun fetchMyMembership(): MembershipQueryResult = withContext(Dispatchers.IO) {
        if (tokenSource()?.isNotBlank() != true) {
            return@withContext MembershipQueryResult.NotLoggedIn
        }
        try {
            val request = Request.Builder()
                .url(AuroraHttpClient.url("membership/me"))
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when {
                    response.code == 401 -> MembershipQueryResult.Unauthorized(
                        message = safeErrorMessage(body, "未授权"),
                    )
                    !response.isSuccessful -> MembershipQueryResult.ServerError(
                        code = response.code,
                        message = safeErrorMessage(body, "HTTP ${response.code}"),
                    )
                    else -> parseSuccessBody(body)
                }
            }
        } catch (ex: IOException) {
            MembershipQueryResult.NetworkFailure(ex.message?.takeIf { it.isNotBlank() } ?: "网络异常")
        } catch (ex: ApiException) {
            if (ex.code == 40100 || ex.code == 40101 || ex.code == 40102) {
                MembershipQueryResult.Unauthorized(ex.message)
            } else {
                MembershipQueryResult.ServerError(ex.code, ex.message)
            }
        } catch (ex: Exception) {
            MembershipQueryResult.ServerError(-1, ex.message?.takeIf { it.isNotBlank() } ?: "解析失败")
        }
    }

    private fun parseSuccessBody(body: String): MembershipQueryResult {
        val data = ApiJson.requireSuccessData(body) as? JSONObject
            ?: return MembershipQueryResult.ServerError(-1, "响应 data 不是对象")
        return MembershipQueryResult.Success(parseSnapshot(data))
    }

    private fun parseSnapshot(json: JSONObject): MembershipStatusSnapshot {
        val contributing = buildList {
            if (!json.isNull("contributingPlanTypes")) {
                val array = json.getJSONArray("contributingPlanTypes")
                for (i in 0 until array.length()) {
                    add(array.getString(i))
                }
            }
        }
        return MembershipStatusSnapshot(
            status = json.getString("status"),
            planType = json.optionalString("planType"),
            contributingPlanTypes = contributing,
            isLifetime = json.getBoolean("isLifetime"),
            membershipStartedAt = json.optionalInstant("membershipStartedAt"),
            membershipExpiresAt = json.optionalInstant("membershipExpiresAt"),
            serverTime = json.optionalInstant("serverTime"),
            activeGrantCount = json.optInt("activeGrantCount", 0),
        )
    }

    private fun safeErrorMessage(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        return runCatching {
            val root = JSONObject(body)
            root.optString("message").ifBlank { fallback }
        }.getOrDefault(fallback)
    }

    private fun JSONObject.optionalString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optionalInstant(key: String): Instant? {
        if (isNull(key)) return null
        val raw = optString(key, "")
        if (raw.isBlank()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }
}
