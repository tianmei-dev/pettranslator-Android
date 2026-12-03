package com.example.pettranslator.payment

import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.auth.AuthSessionManager
import com.example.pettranslator.auth.InMemorySecureTokenStore
import com.example.pettranslator.core.MembershipVipAdapter
import com.example.pettranslator.core.SyncedVipStatusProvider
import com.example.pettranslator.data.auth.AuthActionResult
import com.example.pettranslator.data.auth.AuthActionResultWithSession
import com.example.pettranslator.data.auth.AuthLoginSession
import com.example.pettranslator.data.auth.AuthMeResult
import com.example.pettranslator.data.auth.AuthRepository
import com.example.pettranslator.data.auth.AuthUserProfile
import com.example.pettranslator.data.membership.MembershipPlan
import com.example.pettranslator.data.membership.MembershipPlanCodes
import com.example.pettranslator.data.membership.MembershipPlansRepository
import com.example.pettranslator.data.membership.MembershipQueryResult
import com.example.pettranslator.data.membership.MembershipRefreshBridge
import com.example.pettranslator.data.membership.MembershipStatusRepository
import com.example.pettranslator.data.membership.MembershipStatusSnapshot
import com.example.pettranslator.data.payment.InMemoryPendingPurchaseStore
import com.example.pettranslator.data.payment.PayInstruction
import com.example.pettranslator.data.payment.PayLaunchPolicy
import com.example.pettranslator.data.payment.PaymentError
import com.example.pettranslator.data.payment.PaymentOrder
import com.example.pettranslator.data.payment.PaymentOrderStatus
import com.example.pettranslator.data.payment.PaymentRepository
import com.example.pettranslator.data.payment.PaymentResult
import com.example.pettranslator.data.payment.VipPurchaseCoordinator
import com.example.pettranslator.data.payment.VipPurchaseUiEvent
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.yield
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VipPurchaseCoordinatorTest {
    private val tokenStore = InMemorySecureTokenStore()
    private val authRepo = FakeAuthRepository()
    private lateinit var auth: AuthSessionManager

    @Before
    fun setUp() {
        tokenStore.clear()
        AccessTokenHolder.bindStore(tokenStore)
        AccessTokenHolder.clear()
        AccessTokenHolder.bindStore(tokenStore)
        auth = AuthSessionManager(authRepo, tokenStore)
        auth.restore()
    }

    @Test
    fun blocksPurchaseWhenNotLoggedIn() = runTest {
        val payment = RecordingPaymentRepository()
        val coordinator = coordinator(payment)
        val collect = async { coordinator.events.first() }
        yield()
        coordinator.requestPurchase(MembershipPlanCodes.YEARLY, "WECHAT_PAY", agreementAccepted = true)
        advanceUntilIdle()
        assertEquals(0, payment.createCalls.get())
        assertEquals("请先登录微信账号后再开通会员", (collect.await() as VipPurchaseUiEvent.Notice).message)
    }

    @Test
    fun blocksPurchaseWhenAgreementUnchecked() = runTest {
        login()
        val payment = RecordingPaymentRepository()
        val coordinator = coordinator(payment)
        val collect = async { coordinator.events.first() }
        yield()
        coordinator.requestPurchase(MembershipPlanCodes.YEARLY, "WECHAT_PAY", agreementAccepted = false)
        advanceUntilIdle()
        assertEquals(0, payment.createCalls.get())
        assertEquals("请先阅读并同意会员服务协议和隐私政策", (collect.await() as VipPurchaseUiEvent.Notice).message)
    }

    @Test
    fun planMismatchDoesNotCreateOrder() = runTest {
        login()
        val payment = RecordingPaymentRepository()
        val coordinator = coordinator(
            payment = payment,
            plans = listOf(
                MembershipPlan(MembershipPlanCodes.YEARLY, "年会员", 2990, "29.90", 365, false),
            ),
        )
        val collect = async { coordinator.events.first() }
        yield()
        coordinator.requestPurchase(MembershipPlanCodes.YEARLY, "WECHAT_PAY", agreementAccepted = true)
        advanceUntilIdle()
        assertEquals(0, payment.createCalls.get())
        assertEquals("套餐信息不一致，暂不可下单", (collect.await() as VipPurchaseUiEvent.Notice).message)
    }

    @Test
    fun createOrderOpensCashierWithoutGrantingOnPending() = runTest {
        login()
        val payment = RecordingPaymentRepository(
            createResult = PaymentResult.Success(
                order(
                    status = PaymentOrderStatus.PENDING_PAYMENT,
                    pay = PayInstruction("URL", "https://pok.hzlugun.top/cashier?o=1"),
                ),
            ),
        )
        val membership = FakeMembershipStatusRepository()
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val bridge = MembershipRefreshBridge(membership, vip) { 7L }
        val coordinator = coordinator(payment = payment, membershipBridge = bridge)
        val collect = async { coordinator.events.first { it is VipPurchaseUiEvent.OpenCashier } }
        yield()
        coordinator.requestPurchase(MembershipPlanCodes.YEARLY, "WECHAT_PAY", agreementAccepted = true)
        advanceUntilIdle()
        assertEquals(1, payment.createCalls.get())
        assertTrue(collect.await() is VipPurchaseUiEvent.OpenCashier)
        assertNull(bridge.lastSignal.value)
        assertEquals(0, membership.fetchCalls.get())
        assertFalse(vip.isActive.value)
    }

    @Test
    fun fulfilledRefreshesMembershipWithoutClaimingC1Override() = runTest {
        login()
        val payment = RecordingPaymentRepository(
            createResult = PaymentResult.Success(
                order(status = PaymentOrderStatus.PENDING_PAYMENT, pay = PayInstruction("URL", "https://pok.hzlugun.top/c")),
            ),
            queryResults = mutableListOf(
                PaymentResult.Success(order(status = PaymentOrderStatus.FULFILLED, pay = null)),
            ),
        )
        val membership = FakeMembershipStatusRepository(
            result = MembershipQueryResult.Success(
                MembershipStatusSnapshot(
                    status = MembershipStatusSnapshot.STATUS_ACTIVE,
                    planType = "YEARLY",
                    contributingPlanTypes = listOf("YEARLY"),
                    isLifetime = false,
                    membershipStartedAt = Instant.parse("2026-01-01T00:00:00Z"),
                    membershipExpiresAt = Instant.parse("2027-01-01T00:00:00Z"),
                    serverTime = Instant.parse("2026-01-01T00:00:00Z"),
                    activeGrantCount = 1,
                ),
            ),
        )
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val bridge = MembershipRefreshBridge(membership, vip) { 7L }
        val coordinator = coordinator(payment = payment, membershipBridge = bridge)
        coordinator.onVisibilityChanged(true)
        coordinator.requestPurchase(MembershipPlanCodes.YEARLY, "WECHAT_PAY", agreementAccepted = true)
        advanceUntilIdle()
        assertEquals(1, membership.fetchCalls.get())
        assertEquals(MembershipVipAdapter.VipSignal.Active, bridge.lastSignal.value)
        assertTrue(vip.isActive.value)
    }

    private fun TestScope.coordinator(
        payment: PaymentRepository,
        plans: List<MembershipPlan> = matchingPlans(),
        membershipBridge: MembershipRefreshBridge = MembershipRefreshBridge(
            FakeMembershipStatusRepository(),
            SyncedVipStatusProvider(enableDebugOverride = false),
        ) { 7L },
    ): VipPurchaseCoordinator = VipPurchaseCoordinator(
        scope = this,
        plansRepository = MembershipPlansRepository { Result.success(plans) },
        paymentRepository = payment,
        authSessionManager = auth,
        pendingStore = InMemoryPendingPurchaseStore(),
        payLaunchPolicy = PayLaunchPolicy(allowTestKind = false, cashierHosts = listOf("pok.hzlugun.top")),
        membershipRefresh = membershipBridge,
        elapsedRealtime = { testScheduler.currentTime },
        newRequestId = { "req-1" },
    )

    private fun login() {
        auth.acceptLoginSession(
            AuthLoginSession(
                accessToken = "token-1",
                tokenType = "Bearer",
                expiresAt = null,
                userId = 7L,
                appCode = "pet_translator",
            ),
        )
    }

    private fun matchingPlans() = listOf(
        MembershipPlan(MembershipPlanCodes.MONTHLY, "月会员", 690, "6.90", 30, false),
        MembershipPlan(MembershipPlanCodes.YEARLY, "年会员", 1990, "19.90", 365, false),
        MembershipPlan(MembershipPlanCodes.LIFETIME, "永久会员", 3990, "39.90", null, true),
    )

    private fun order(
        status: PaymentOrderStatus,
        pay: PayInstruction?,
    ) = PaymentOrder(
        orderNo = "CV1001",
        planCode = MembershipPlanCodes.YEARLY,
        amountFen = 1990,
        amountDisplay = "19.90",
        currency = "CNY",
        status = status,
        payChannel = "WECHAT_PAY",
        expiresAt = null,
        paidAt = null,
        fulfilledAt = null,
        serverTime = Instant.parse("2026-01-01T00:00:00Z"),
        pay = pay,
    )

    private class FakeAuthRepository : AuthRepository {
        override suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession =
            AuthActionResultWithSession.ServerError(1, "unused")
        override suspend fun fetchMe(): AuthMeResult =
            AuthMeResult.Success(AuthUserProfile(7L, "pet_translator", "ACTIVE"))
        override suspend fun logout(): AuthActionResult = AuthActionResult.Success
        override suspend fun deleteAccount(): AuthActionResult = AuthActionResult.Success
    }

    private class FakeMembershipStatusRepository(
        private val result: MembershipQueryResult = MembershipQueryResult.NotLoggedIn,
    ) : MembershipStatusRepository {
        val fetchCalls = AtomicInteger()
        override suspend fun fetchMyMembership(): MembershipQueryResult {
            fetchCalls.incrementAndGet()
            return result
        }
    }

    private class RecordingPaymentRepository(
        private val createResult: PaymentResult<PaymentOrder> = PaymentResult.Failure(PaymentError.Malformed),
        private val queryResults: MutableList<PaymentResult<PaymentOrder>> = mutableListOf(),
    ) : PaymentRepository {
        val createCalls = AtomicInteger()
        override suspend fun createOrder(
            planCode: String,
            clientRequestId: String,
            payChannel: String,
        ): PaymentResult<PaymentOrder> {
            createCalls.incrementAndGet()
            return createResult
        }

        override suspend fun queryOrder(orderNo: String): PaymentResult<PaymentOrder> =
            if (queryResults.isEmpty()) {
                PaymentResult.Failure(PaymentError.Network("none"))
            } else {
                queryResults.removeAt(0)
            }
    }
}
