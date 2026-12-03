package com.example.pettranslator.data.payment

import java.time.Instant

enum class PaymentOrderStatus {
    PENDING_PAYMENT,
    PAID,
    FULFILLED,
    EXPIRED,
    UNKNOWN,
    ;

    companion object {
        fun parse(value: String?): PaymentOrderStatus =
            entries.firstOrNull { it != UNKNOWN && it.name == value } ?: UNKNOWN
    }
}

/** pay.value is a signed cashier URL — never log or persist. */
data class PayInstruction(val kind: String, val value: String?) {
    override fun toString(): String = "PayInstruction(kind=$kind, value=[REDACTED])"
}

data class PaymentOrder(
    val orderNo: String,
    val planCode: String,
    val amountFen: Int,
    val amountDisplay: String,
    val currency: String,
    val status: PaymentOrderStatus,
    val payChannel: String?,
    val expiresAt: Instant?,
    val paidAt: Instant?,
    val fulfilledAt: Instant?,
    val serverTime: Instant?,
    val pay: PayInstruction?,
)

sealed interface PaymentError {
    data object Unauthorized : PaymentError
    data object ClientRequestConflict : PaymentError
    data object LifetimeAlreadyActive : PaymentError
    data object PlanDisabled : PaymentError
    data object PlanNotFound : PaymentError
    data object OrderNotFound : PaymentError
    data object PaymentConfigMissing : PaymentError
    data class Network(val message: String) : PaymentError
    data class Http(val status: Int, val code: Int?, val message: String) : PaymentError
    data object Malformed : PaymentError
}

sealed interface PaymentResult<out T> {
    data class Success<T>(val value: T) : PaymentResult<T>
    data class Failure(val error: PaymentError) : PaymentResult<Nothing>
}
