package com.example.pettranslator.data.payment

import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.auth.AuthSessionManager
import com.example.pettranslator.core.MembershipVipAdapter
import com.example.pettranslator.data.auth.AuthState
import com.example.pettranslator.data.membership.MembershipPlansRepository
import com.example.pettranslator.data.membership.MembershipRefreshBridge
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface VipPurchaseUiEvent {
    data class Notice(val message: String) : VipPurchaseUiEvent
    data class OpenCashier(val url: String) : VipPurchaseUiEvent {
        override fun toString(): String = "OpenCashier(url=[REDACTED])"
    }
}

sealed interface VipPurchasePhase {
    data object Idle : VipPurchasePhase
    data object Creating : VipPurchasePhase
    data class AwaitingPayment(
        val orderNo: String,
        val status: PaymentOrderStatus,
        val pendingConfirm: Boolean = false,
    ) : VipPurchasePhase
    data object ConfirmingMembership : VipPurchasePhase
}

data class VipPurchaseUiState(
    val phase: VipPurchasePhase = VipPurchasePhase.Idle,
    val busy: Boolean = false,
)

/**
 * Page-facing purchase orchestrator: agreement/login gate → plan consistency → create order →
 * open Yusen cashier → bounded poll → membership refresh (no C1 override yet).
 */
class VipPurchaseCoordinator(
    private val scope: CoroutineScope,
    private val plansRepository: MembershipPlansRepository,
    private val paymentRepository: PaymentRepository,
    private val authSessionManager: AuthSessionManager,
    private val pendingStore: PendingPurchaseStore,
    private val payLaunchPolicy: PayLaunchPolicy,
    private val membershipRefresh: MembershipRefreshBridge,
    private val elapsedRealtime: () -> Long,
    private val newRequestId: () -> String = { UUID.randomUUID().toString() },
) {
    private val createMutex = Mutex()
    private val mutableState = MutableStateFlow(VipPurchaseUiState())
    val state: StateFlow<VipPurchaseUiState> = mutableState.asStateFlow()

    private val mutableEvents = MutableSharedFlow<VipPurchaseUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<VipPurchaseUiEvent> = mutableEvents.asSharedFlow()

    private var pollJob: Job? = null
    private var pollSessionStart = 0L
    private var consecutiveFailures = 0
    private var visible = true
    private var lastCashierLaunchAt: Long? = null
    private var retryClientRequestId: String? = null
    private var retryPlanCode: String? = null
    private val completedOrders = mutableSetOf<String>()

    fun onVisibilityChanged(isVisible: Boolean) {
        visible = isVisible
        if (!isVisible) {
            pollJob?.cancel()
            pollJob = null
            return
        }
        resumePendingIfNeeded()
    }

    fun requestPurchase(
        planCode: String,
        payChannel: String,
        agreementAccepted: Boolean,
    ) {
        if (mutableState.value.busy) return
        if (!agreementAccepted) {
            emitNotice("请先阅读并同意会员服务协议和隐私政策")
            return
        }
        val auth = authSessionManager.state.value
        if (auth !is AuthState.LoggedIn || !AccessTokenHolder.hasToken()) {
            emitNotice("请先登录微信账号后再开通会员")
            return
        }
        val local = LocalVipPlanConsistency.localOf(planCode)
        if (local == null) {
            emitNotice("套餐不可用")
            return
        }
        mutableState.update { it.copy(busy = true, phase = VipPurchasePhase.Creating) }
        scope.launch {
            try {
                createAndLaunch(auth.userId, local, payChannel)
            } finally {
                mutableState.update { current ->
                    if (current.phase is VipPurchasePhase.Creating) {
                        current.copy(busy = false, phase = VipPurchasePhase.Idle)
                    } else {
                        current.copy(busy = false)
                    }
                }
            }
        }
    }

    private suspend fun createAndLaunch(
        userId: Long,
        local: LocalVipPlanConsistency.LocalPlan,
        payChannel: String,
    ) = createMutex.withLock {
        val plansResult = plansRepository.fetchPlans()
        val serverPlans = plansResult.getOrElse {
            emitNotice("套餐校验失败，请稍后重试")
            return@withLock
        }
        val matched = LocalVipPlanConsistency.findConsistentServerPlan(local.planCode, serverPlans)
        if (matched == null) {
            emitNotice("套餐信息不一致，暂不可下单")
            return@withLock
        }

        val reuse = retryClientRequestId != null &&
            retryPlanCode == local.planCode &&
            pendingStore.read()?.let {
                it.ownerUserId == userId && it.planCode == local.planCode && it.orderNo == null
            } == true
        val clientRequestId = if (reuse) {
            retryClientRequestId!!
        } else {
            newRequestId().also { id ->
                pendingStore.write(
                    PendingPurchaseRecord(userId, local.planCode, id, orderNo = null, payChannel = payChannel),
                )
            }
        }

        when (val result = paymentRepository.createOrder(local.planCode, clientRequestId, payChannel)) {
            is PaymentResult.Failure -> {
                val keepRetry = when (result.error) {
                    PaymentError.Unauthorized,
                    PaymentError.ClientRequestConflict,
                    PaymentError.LifetimeAlreadyActive,
                    PaymentError.PlanDisabled,
                    PaymentError.PlanNotFound,
                    -> false
                    else -> true
                }
                if (keepRetry) {
                    retryClientRequestId = clientRequestId
                    retryPlanCode = local.planCode
                } else {
                    retryClientRequestId = null
                    retryPlanCode = null
                    pendingStore.clear()
                }
                emitNotice(createFailureMessage(result.error))
            }
            is PaymentResult.Success -> {
                val order = result.value
                if (order.planCode != local.planCode || order.amountFen != local.priceFen) {
                    pendingStore.clear()
                    retryClientRequestId = null
                    retryPlanCode = null
                    emitNotice("订单金额异常，已取消")
                    return@withLock
                }
                retryClientRequestId = null
                retryPlanCode = null
                pendingStore.write(
                    PendingPurchaseRecord(
                        ownerUserId = userId,
                        planCode = local.planCode,
                        clientRequestId = clientRequestId,
                        orderNo = order.orderNo,
                        payChannel = payChannel,
                    ),
                )
                mutableState.update {
                    it.copy(
                        phase = VipPurchasePhase.AwaitingPayment(order.orderNo, order.status),
                    )
                }
                consecutiveFailures = 0
                pollSessionStart = elapsedRealtime()
                restartPolling(order.orderNo)
                when (val decision = payLaunchPolicy.decide(order.pay)) {
                    is PayLaunchDecision.OpenCashier -> openCashier(decision.url)
                    PayLaunchDecision.TestPayment -> emitNotice("测试支付环境，请等待服务端确认")
                    is PayLaunchDecision.Rejected -> emitNotice("收银台链接无效")
                }
            }
        }
    }

    fun resumePendingIfNeeded() {
        val auth = authSessionManager.state.value as? AuthState.LoggedIn ?: return
        if (!AccessTokenHolder.hasToken()) return
        val pending = pendingStore.read()?.takeIf { it.ownerUserId == auth.userId } ?: return
        val orderNo = pending.orderNo ?: return
        if (orderNo in completedOrders) return
        val phase = mutableState.value.phase
        if (phase is VipPurchasePhase.AwaitingPayment && phase.orderNo == orderNo) {
            pollSessionStart = elapsedRealtime()
            consecutiveFailures = 0
            restartPolling(orderNo)
            return
        }
        if (phase !is VipPurchasePhase.Idle && phase !is VipPurchasePhase.AwaitingPayment) return
        mutableState.update {
            it.copy(phase = VipPurchasePhase.AwaitingPayment(orderNo, PaymentOrderStatus.UNKNOWN))
        }
        pollSessionStart = elapsedRealtime()
        consecutiveFailures = 0
        restartPolling(orderNo)
    }

    private fun restartPolling(orderNo: String) {
        pollJob?.cancel()
        if (!visible) return
        pollJob = scope.launch {
            while (true) {
                val status = queryOnce(orderNo) ?: break
                val delayMs = PaymentPollPolicy.nextDelayMillis(
                    status,
                    elapsedRealtime() - pollSessionStart,
                    consecutiveFailures,
                )
                if (delayMs == null) {
                    if (status != PaymentOrderStatus.FULFILLED && status != PaymentOrderStatus.EXPIRED) {
                        mutableState.update { current ->
                            val awaiting = current.phase as? VipPurchasePhase.AwaitingPayment
                            if (awaiting != null && awaiting.orderNo == orderNo) {
                                current.copy(phase = awaiting.copy(pendingConfirm = true))
                            } else {
                                current
                            }
                        }
                        emitNotice("支付结果待确认，请稍后返回查看")
                    }
                    break
                }
                delay(delayMs)
            }
        }
    }

    private suspend fun queryOnce(orderNo: String): PaymentOrderStatus? {
        when (val result = paymentRepository.queryOrder(orderNo)) {
            is PaymentResult.Success -> {
                consecutiveFailures = 0
                val order = result.value
                if (order.orderNo != orderNo) return PaymentOrderStatus.UNKNOWN
                mutableState.update {
                    it.copy(phase = VipPurchasePhase.AwaitingPayment(order.orderNo, order.status))
                }
                when (order.status) {
                    PaymentOrderStatus.FULFILLED -> {
                        onFulfilled(orderNo)
                        return PaymentOrderStatus.FULFILLED
                    }
                    PaymentOrderStatus.EXPIRED -> {
                        emitNotice("订单已过期")
                        return PaymentOrderStatus.EXPIRED
                    }
                    else -> return order.status
                }
            }
            is PaymentResult.Failure -> {
                when (result.error) {
                    PaymentError.OrderNotFound -> {
                        pendingStore.clear()
                        mutableState.update { it.copy(phase = VipPurchasePhase.Idle) }
                        emitNotice("订单不存在")
                        return null
                    }
                    PaymentError.Unauthorized -> {
                        emitNotice("登录已失效，请重新登录")
                        return null
                    }
                    else -> {
                        consecutiveFailures++
                        val known = (mutableState.value.phase as? VipPurchasePhase.AwaitingPayment)?.status
                            ?: PaymentOrderStatus.UNKNOWN
                        return known
                    }
                }
            }
        }
    }

    private suspend fun onFulfilled(orderNo: String) {
        if (!completedOrders.add(orderNo)) return
        pollJob?.cancel()
        pendingStore.clear()
        mutableState.update { it.copy(phase = VipPurchasePhase.ConfirmingMembership, busy = true) }
        val signal = membershipRefresh.refreshAfterFulfilled()
        mutableState.update { it.copy(phase = VipPurchasePhase.Idle, busy = false) }
        when (signal) {
            MembershipVipAdapter.VipSignal.Active ->
                emitNotice("支付已确认，会员权益已生效")
            MembershipVipAdapter.VipSignal.Inactive ->
                emitNotice("支付已确认，会员同步中，请稍后查看")
            MembershipVipAdapter.VipSignal.Unknown ->
                emitNotice("支付已确认，会员状态待确认")
        }
    }

    private fun openCashier(url: String) {
        val now = elapsedRealtime()
        val last = lastCashierLaunchAt
        if (last != null && now - last < CASHIER_DEBOUNCE_MS) return
        lastCashierLaunchAt = now
        mutableEvents.tryEmit(VipPurchaseUiEvent.OpenCashier(url))
    }

    private fun emitNotice(message: String) {
        mutableEvents.tryEmit(VipPurchaseUiEvent.Notice(message))
    }

    private fun createFailureMessage(error: PaymentError): String = when (error) {
        PaymentError.Unauthorized -> "登录已失效，请重新登录"
        PaymentError.ClientRequestConflict -> "请求冲突，请稍后重试"
        PaymentError.LifetimeAlreadyActive -> "已是永久会员"
        PaymentError.PlanDisabled, PaymentError.PlanNotFound -> "套餐不可用"
        PaymentError.PaymentConfigMissing -> "支付暂不可用"
        PaymentError.OrderNotFound -> "订单不存在"
        is PaymentError.Network -> "网络异常，请稍后重试"
        is PaymentError.Http -> error.message.ifBlank { "下单失败" }
        PaymentError.Malformed -> "服务响应异常"
    }

    companion object {
        private const val CASHIER_DEBOUNCE_MS = 1_500L
    }
}
