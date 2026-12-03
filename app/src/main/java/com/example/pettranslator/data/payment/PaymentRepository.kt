package com.example.pettranslator.data.payment

interface PaymentRepository {
    suspend fun createOrder(
        planCode: String,
        clientRequestId: String,
        payChannel: String,
    ): PaymentResult<PaymentOrder>

    suspend fun queryOrder(orderNo: String): PaymentResult<PaymentOrder>
}
