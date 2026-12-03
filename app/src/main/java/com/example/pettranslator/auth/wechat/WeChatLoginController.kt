package com.example.pettranslator.auth.wechat

import com.example.pettranslator.auth.AuthSessionManager
import com.example.pettranslator.data.auth.AuthActionResultWithSession
import com.example.pettranslator.data.membership.MembershipRefreshBridge
import com.example.pettranslator.privacy.PrivacyGate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface WeChatServerLoginPhase {
    data object Idle : WeChatServerLoginPhase
    data object InProgress : WeChatServerLoginPhase
    data object Success : WeChatServerLoginPhase
    data class Failed(val message: String) : WeChatServerLoginPhase
}

/**
 * Wires OpenSDK authorization → AuthSessionManager.loginWithWechatCode.
 * Never logs WeChat code / token. Membership refresh is optional and does not override C1.
 */
class WeChatLoginController(
    private val scope: CoroutineScope,
    private val sdk: WeChatSdkBridge,
    store: PendingWeChatAuthorizationStore,
    private val authSessionManager: AuthSessionManager,
    private val membershipRefresh: MembershipRefreshBridge? = null,
) {
    private val mutableServerPhase = MutableStateFlow<WeChatServerLoginPhase>(WeChatServerLoginPhase.Idle)
    val serverLoginPhase: StateFlow<WeChatServerLoginPhase> = mutableServerPhase.asStateFlow()

    private val mutableNotices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val notices: SharedFlow<String> = mutableNotices.asSharedFlow()

    private var loginGeneration = 0L

    private val handoff = WeChatServerLoginEntry { request ->
        val generation = ++loginGeneration
        mutableServerPhase.value = WeChatServerLoginPhase.InProgress
        scope.launch {
            if (!PrivacyGate.isGranted() || generation != loginGeneration) {
                if (generation == loginGeneration) {
                    mutableServerPhase.value = WeChatServerLoginPhase.Idle
                }
                return@launch
            }
            when (val result = authSessionManager.loginWithWechatCode(request.code)) {
                is AuthActionResultWithSession.Success -> {
                    if (generation != loginGeneration) return@launch
                    mutableServerPhase.value = WeChatServerLoginPhase.Success
                    mutableNotices.tryEmit("登录成功")
                    // VIP sync is driven by AuthSessionManager → MembershipRefreshBridge observer.
                    membershipRefresh?.beginAccountSession(result.session.userId)
                    membershipRefresh?.refreshAfterFulfilled()
                }
                is AuthActionResultWithSession.NetworkFailure -> {
                    if (generation != loginGeneration) return@launch
                    val message = "网络异常，登录失败"
                    mutableServerPhase.value = WeChatServerLoginPhase.Failed(message)
                    mutableNotices.tryEmit(message)
                }
                is AuthActionResultWithSession.ServerError -> {
                    if (generation != loginGeneration) return@launch
                    val message = "登录失败，请稍后重试"
                    mutableServerPhase.value = WeChatServerLoginPhase.Failed(message)
                    mutableNotices.tryEmit(message)
                }
            }
        }
    }

    val authorization = WeChatAuthorizationCoordinator(
        sdk = sdk,
        store = store,
        serverLogin = handoff,
        consentAllowed = { PrivacyGate.isGranted() },
    )

    val authorizationStatus: StateFlow<WeChatAuthorizationStatus> = authorization.status

    fun startLogin() {
        if (!PrivacyGate.isGranted()) {
            mutableNotices.tryEmit("请先同意应用隐私政策后再使用微信登录")
            return
        }
        mutableServerPhase.value = WeChatServerLoginPhase.Idle
        authorization.start()
        // Immediate feedback for sync failures (e.g. empty AppID) before any callback.
        wechatAuthorizationUserMessage(authorization.status.value)?.let { mutableNotices.tryEmit(it) }
    }

    fun cancel(privacyWithdrawn: Boolean = false) {
        loginGeneration++
        authorization.cancel(privacyWithdrawn)
        mutableServerPhase.value = WeChatServerLoginPhase.Idle
    }
}
