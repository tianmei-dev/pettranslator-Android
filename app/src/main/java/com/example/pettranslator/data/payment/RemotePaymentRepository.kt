package com.example.pettranslator.data.payment

import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.network.AuroraHttpClient
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class RemotePaymentRepository(
    private val httpClient: OkHttpClient = AuroraHttpClient.client,
    private val tokenSource: () -> String? = { AccessTokenHolder.get() },
) : PaymentRepository {

    override suspend fun createOrder(
        planCode: String,
        clientRequestId: String,
        payChannel: String,
    ): PaymentResult<PaymentOrder> = withContext(Dispatchers.IO) {
        val token = tokenSource()?.takeIf { it.isNotBlank() }
            ?: return@withContext PaymentResult.Failure(PaymentError.Unauthorized)
        val payload = JSONObject()
            .put("planCode", planCode)
            .put("clientRequestId", clientRequestId)
            .put("payChannel", payChannel)
            .toString()
        val request = Request.Builder()
            .url(AuroraHttpClient.url(ORDERS_PATH))
            .post(payload.toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer $token")
            .build()
        execute(request) { parseOrder(it) }
    }

    override suspend fun queryOrder(orderNo: String): PaymentResult<PaymentOrder> =
        withContext(Dispatchers.IO) {
            require(orderNo.isNotBlank())
            val token = tokenSource()?.takeIf { it.isNotBlank() }
                ?: return@withContext PaymentResult.Failure(PaymentError.Unauthorized)
            val encoded = URLEncoder.encode(orderNo, Charsets.UTF_8.name())
            val request = Request.Builder()
                .url(AuroraHttpClient.url("$ORDERS_PATH/$encoded"))
                .get()
                .header("Authorization", "Bearer $token")
                .build()
            execute(request) { parseOrder(it) }
        }

    private fun <T> execute(request: Request, parse: (JSONObject) -> T): PaymentResult<T> {
        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                mapResponse(response.code, body, parse)
            }
        } catch (_: IOException) {
            PaymentResult.Failure(PaymentError.Network("网络异常"))
        } catch (_: Exception) {
            PaymentResult.Failure(PaymentError.Malformed)
        }
    }

    private fun <T> mapResponse(
        httpStatus: Int,
        body: String,
        parse: (JSONObject) -> T,
    ): PaymentResult<T> {
        val root = runCatching { body.takeIf { it.isNotBlank() }?.let(::JSONObject) }.getOrNull()
        val code = root?.takeIf { it.has("code") && !it.isNull("code") }?.optInt("code")
        if (httpStatus !in 200..299 || (code != null && code != 0)) {
            return PaymentResult.Failure(mapError(httpStatus, code, root?.optString("message")))
        }
        if (root == null || code == null) return PaymentResult.Failure(PaymentError.Malformed)
        val data = root.opt("data")
        if (data == null || data == JSONObject.NULL || data !is JSONObject) {
            return PaymentResult.Failure(PaymentError.Malformed)
        }
        return try {
            PaymentResult.Success(parse(data))
        } catch (_: Exception) {
            PaymentResult.Failure(PaymentError.Malformed)
        }
    }

    private fun mapError(status: Int, code: Int?, message: String?): PaymentError = when (code) {
        40100, 40101, 40102 -> PaymentError.Unauthorized
        40011 -> PaymentError.ClientRequestConflict
        40012 -> PaymentError.LifetimeAlreadyActive
        40008 -> PaymentError.PlanDisabled
        40401 -> PaymentError.PlanNotFound
        40403 -> PaymentError.OrderNotFound
        50003 -> PaymentError.PaymentConfigMissing
        else -> when {
            status == 401 -> PaymentError.Unauthorized
            else -> PaymentError.Http(
                status = status,
                code = code,
                message = message?.takeIf { it.isNotBlank() } ?: "请求失败",
            )
        }
    }

    private fun parseOrder(json: JSONObject): PaymentOrder {
        val pay = json.optJSONObject("pay")?.let { p ->
            PayInstruction(
                kind = p.optString("kind"),
                value = if (p.has("value") && !p.isNull("value")) p.getString("value") else null,
            )
        }
        return PaymentOrder(
            orderNo = json.getString("orderNo").also { require(it.isNotBlank()) },
            planCode = json.getString("planCode"),
            amountFen = json.getInt("amountFen"),
            amountDisplay = json.getString("amountDisplay"),
            currency = json.optString("currency", "CNY"),
            status = PaymentOrderStatus.parse(json.optString("status")),
            payChannel = json.optionalString("payChannel"),
            expiresAt = json.optionalInstant("expiresAt"),
            paidAt = json.optionalInstant("paidAt"),
            fulfilledAt = json.optionalInstant("fulfilledAt"),
            serverTime = json.optionalInstant("serverTime"),
            pay = pay,
        )
    }

    private fun JSONObject.optionalString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun JSONObject.optionalInstant(key: String): Instant? {
        if (isNull(key)) return null
        val raw = optString(key, "")
        if (raw.isBlank()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    companion object {
        const val ORDERS_PATH = "payment/orders"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
