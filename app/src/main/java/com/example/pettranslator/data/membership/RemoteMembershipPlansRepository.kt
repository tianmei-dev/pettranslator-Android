package com.example.pettranslator.data.membership

import com.example.pettranslator.network.ApiException
import com.example.pettranslator.network.ApiJson
import com.example.pettranslator.network.AuroraHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

class RemoteMembershipPlansRepository(
    private val httpClient: okhttp3.OkHttpClient = AuroraHttpClient.client,
) : MembershipPlansRepository {

    override suspend fun fetchPlans(): Result<List<MembershipPlan>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(AuroraHttpClient.url("membership/plans"))
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw ApiException(response.code, body.ifBlank { "HTTP ${response.code}" })
                }
                val data = ApiJson.requireSuccessData(body)
                val plans = ApiJson.asObjectArray(data).map(::parsePlan)
                if (plans.isEmpty()) {
                    throw ApiException(-1, "套餐列表为空")
                }
                MembershipPlan.sortCatalog(plans)
            }
        }
    }

    private fun parsePlan(json: JSONObject): MembershipPlan {
        val planCode = json.getString("planCode")
        val displayName = json.getString("displayName")
        val priceFen = json.getInt("priceFen")
        val priceDisplay = json.getString("priceDisplay")
        val durationDays = if (json.isNull("durationDays")) null else json.getInt("durationDays")
        val isLifetime = json.getBoolean("isLifetime")
        return MembershipPlan(
            planCode = planCode,
            displayName = displayName,
            priceFen = priceFen,
            priceDisplay = priceDisplay,
            durationDays = durationDays,
            isLifetime = isLifetime,
        )
    }
}
