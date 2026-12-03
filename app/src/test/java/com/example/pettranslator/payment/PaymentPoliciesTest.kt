package com.example.pettranslator.payment

import com.example.pettranslator.data.payment.PayInstruction
import com.example.pettranslator.data.payment.PayLaunchDecision
import com.example.pettranslator.data.payment.PayLaunchPolicy
import com.example.pettranslator.data.payment.PaymentOrderStatus
import com.example.pettranslator.data.payment.PaymentPollPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentPoliciesTest {
    private val hosts = listOf("pok.hzlugun.top")
    private val release = PayLaunchPolicy(allowTestKind = false, cashierHosts = hosts)
    private val debug = PayLaunchPolicy(allowTestKind = true, cashierHosts = hosts)

    @Test
    fun acceptsWhitelistedHttpsCashierUrl() {
        val decision = release.decide(PayInstruction("URL", "https://pok.hzlugun.top/pay?x=1"))
        assertTrue(decision is PayLaunchDecision.OpenCashier)
    }

    @Test
    fun rejectsForeignHostAndHttpAndTestInRelease() {
        assertEquals(
            PayLaunchDecision.Reason.HostNotAllowed,
            (release.decide(PayInstruction("URL", "https://evil.example/pay")) as PayLaunchDecision.Rejected).reason,
        )
        assertEquals(
            PayLaunchDecision.Reason.NonHttpsUrl,
            (release.decide(PayInstruction("URL", "http://pok.hzlugun.top/pay")) as PayLaunchDecision.Rejected).reason,
        )
        assertEquals(
            PayLaunchDecision.Reason.TestKindNotAllowed,
            (release.decide(PayInstruction("TEST", null)) as PayLaunchDecision.Rejected).reason,
        )
        assertEquals(PayLaunchDecision.TestPayment, debug.decide(PayInstruction("TEST", null)))
    }

    @Test
    fun pollPolicyIsBoundedAndStopsOnTerminalStatus() {
        assertEquals(2_000L, PaymentPollPolicy.nextDelayMillis(PaymentOrderStatus.PENDING_PAYMENT, 0, 0))
        assertEquals(10_000L, PaymentPollPolicy.nextDelayMillis(PaymentOrderStatus.PENDING_PAYMENT, 60_000, 0))
        assertNull(PaymentPollPolicy.nextDelayMillis(PaymentOrderStatus.FULFILLED, 0, 0))
        assertNull(PaymentPollPolicy.nextDelayMillis(PaymentOrderStatus.EXPIRED, 0, 0))
        assertNull(
            PaymentPollPolicy.nextDelayMillis(
                PaymentOrderStatus.PENDING_PAYMENT,
                PaymentPollPolicy.MAX_SESSION_MS,
                0,
            ),
        )
        assertEquals(
            listOf(2_000L, 5_000L, 10_000L, 30_000L, 30_000L),
            (1..5).map { PaymentPollPolicy.nextDelayMillis(PaymentOrderStatus.PENDING_PAYMENT, 0, it) },
        )
    }
}
