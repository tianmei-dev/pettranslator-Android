package com.example.pettranslator

import android.app.Application
import android.os.SystemClock
import com.example.pettranslator.auth.AccessTokenHolder
import com.example.pettranslator.auth.AuthSessionManager
import com.example.pettranslator.auth.EncryptedSecureTokenStore
import com.example.pettranslator.auth.admin.AdminSessionManager
import com.example.pettranslator.auth.admin.EncryptedAdminSessionStore
import com.example.pettranslator.auth.admin.RemoteAdminAuthRepository
import com.example.pettranslator.auth.wechat.AndroidWeChatSdkBridge
import com.example.pettranslator.auth.wechat.SharedPreferencesWeChatAuthorizationStore
import com.example.pettranslator.auth.wechat.WeChatLoginController
import com.example.pettranslator.core.SyncedVipStatusProvider
import com.example.pettranslator.data.auth.AuthState
import com.example.pettranslator.data.auth.RemoteAuthRepository
import com.example.pettranslator.data.membership.MembershipPlansRepository
import com.example.pettranslator.data.membership.MembershipRefreshBridge
import com.example.pettranslator.data.membership.MembershipStatusRepository
import com.example.pettranslator.data.membership.RemoteMembershipPlansRepository
import com.example.pettranslator.data.membership.RemoteMembershipStatusRepository
import com.example.pettranslator.data.payment.PayLaunchPolicy
import com.example.pettranslator.data.payment.PaymentRepository
import com.example.pettranslator.data.payment.RemotePaymentRepository
import com.example.pettranslator.data.payment.SharedPreferencesPendingPurchaseStore
import com.example.pettranslator.data.payment.VipPurchaseCoordinator
import com.example.pettranslator.network.AuroraHttpClient
import com.example.pettranslator.privacy.PrivacyGate
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PetTranslatorApplication : Application() {
    lateinit var membershipPlansRepository: MembershipPlansRepository
        private set
    lateinit var membershipStatusRepository: MembershipStatusRepository
        private set
    lateinit var authSessionManager: AuthSessionManager
        private set
    lateinit var paymentRepository: PaymentRepository
        private set
    lateinit var syncedVipStatus: SyncedVipStatusProvider
        private set
    lateinit var membershipRefreshBridge: MembershipRefreshBridge
        private set
    lateinit var vipPurchaseCoordinator: VipPurchaseCoordinator
        private set
    lateinit var weChatSdkBridge: AndroidWeChatSdkBridge
        private set
    lateinit var weChatLoginController: WeChatLoginController
        private set
    lateinit var adminSessionManager: AdminSessionManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val tokenStore = EncryptedSecureTokenStore(this)
        AccessTokenHolder.bindStore(tokenStore)
        AuroraHttpClient.setAccessTokenProvider { AccessTokenHolder.get() }
        membershipPlansRepository = RemoteMembershipPlansRepository()
        membershipStatusRepository = RemoteMembershipStatusRepository()
        authSessionManager = AuthSessionManager(RemoteAuthRepository(), tokenStore).also { it.restore() }
        syncedVipStatus = SyncedVipStatusProvider(enableDebugOverride = BuildConfig.DEBUG)
        membershipRefreshBridge = MembershipRefreshBridge(
            repository = membershipStatusRepository,
            vipStatus = syncedVipStatus,
            currentUserId = {
                (authSessionManager.state.value as? AuthState.LoggedIn)?.userId
            },
        )
        adminSessionManager = AdminSessionManager(
            repository = RemoteAdminAuthRepository(),
            store = EncryptedAdminSessionStore(this),
            vipStatus = syncedVipStatus,
            scope = appScope,
            privacyAllowed = { PrivacyGate.isGranted() },
        ).also { it.restore() }
        paymentRepository = RemotePaymentRepository()
        vipPurchaseCoordinator = VipPurchaseCoordinator(
            scope = appScope,
            plansRepository = membershipPlansRepository,
            paymentRepository = paymentRepository,
            authSessionManager = authSessionManager,
            pendingStore = SharedPreferencesPendingPurchaseStore(this),
            payLaunchPolicy = PayLaunchPolicy(
                allowTestKind = BuildConfig.DEBUG,
                cashierHosts = PayLaunchPolicy.parseHosts(BuildConfig.PAYMENT_CASHIER_HOSTS),
            ),
            membershipRefresh = membershipRefreshBridge,
            elapsedRealtime = { SystemClock.elapsedRealtime() },
        )
        weChatSdkBridge = AndroidWeChatSdkBridge(this, BuildConfig.WECHAT_APP_ID)
        weChatLoginController = WeChatLoginController(
            scope = appScope,
            sdk = weChatSdkBridge,
            store = SharedPreferencesWeChatAuthorizationStore(this),
            authSessionManager = authSessionManager,
            membershipRefresh = membershipRefreshBridge,
        )
        observeAuthForEntitlements()
        File(cacheDir, "pet_recordings").listFiles()?.filter {
            it.isFile && it.name.startsWith("capture_") && it.extension == "pcm"
        }?.forEach { it.delete() }
    }

    fun onAppResumed() {
        appScope.launch {
            membershipRefreshBridge.onAppResume()
            adminSessionManager.revalidate()
        }
    }

    private fun observeAuthForEntitlements() {
        appScope.launch {
            var previous = authSessionManager.state.value
            if (previous is AuthState.LoggedIn) {
                membershipRefreshBridge.refresh()
            }
            authSessionManager.state.collect { state ->
                when (state) {
                    AuthState.LoggedOut, AuthState.SessionInvalid -> {
                        if (previous is AuthState.LoggedIn) {
                            membershipRefreshBridge.invalidateSession()
                        }
                    }
                    is AuthState.LoggedIn -> {
                        val was = previous
                        if (was !is AuthState.LoggedIn || was.userId != state.userId) {
                            membershipRefreshBridge.beginAccountSession(state.userId)
                            membershipRefreshBridge.refresh()
                        }
                    }
                }
                previous = state
            }
        }
    }
}
