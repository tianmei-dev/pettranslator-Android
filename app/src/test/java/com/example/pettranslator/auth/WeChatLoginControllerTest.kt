package com.example.pettranslator.auth

import com.example.pettranslator.auth.wechat.InMemoryPendingWeChatAuthorizationStore
import com.example.pettranslator.auth.wechat.WeChatAuthorizationStatus
import com.example.pettranslator.auth.wechat.WeChatLoginController
import com.example.pettranslator.auth.wechat.WeChatSdkAvailability
import com.example.pettranslator.auth.wechat.WeChatSdkBridge
import com.example.pettranslator.auth.wechat.WeChatServerLoginPhase
import com.example.pettranslator.data.auth.AuthActionResult
import com.example.pettranslator.data.auth.AuthActionResultWithSession
import com.example.pettranslator.data.auth.AuthLoginSession
import com.example.pettranslator.data.auth.AuthMeResult
import com.example.pettranslator.data.auth.AuthRepository
import com.example.pettranslator.data.auth.AuthState
import com.example.pettranslator.data.auth.AuthUserProfile
import com.example.pettranslator.privacy.PrivacyGate
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WeChatLoginControllerTest {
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
        PrivacyGate.allow()
    }

    @Test
    fun emptyAppIdEmitsNotOpenNoticeAndDoesNotLogin() = runTest {
        val sdk = FakeSdk(WeChatSdkAvailability.AppIdMissing)
        val controller = WeChatLoginController(
            scope = this,
            sdk = sdk,
            store = InMemoryPendingWeChatAuthorizationStore(),
            authSessionManager = auth,
        )
        val notice = async { controller.notices.first() }
        yield()
        controller.startLogin()
        advanceUntilIdle()
        assertEquals("微信登录暂未开放", notice.await())
        assertEquals(WeChatAuthorizationStatus.AppIdMissing, controller.authorizationStatus.value)
        assertEquals(0, authRepo.loginCalls.get())
        assertTrue(auth.state.value is AuthState.LoggedOut)
        assertFalse(sdk.sendCalled)
    }

    @Test
    fun successfulCodeExchangeSavesSession() = runTest {
        val sdk = FakeSdk(WeChatSdkAvailability.Ready)
        val store = InMemoryPendingWeChatAuthorizationStore()
        val controller = WeChatLoginController(
            scope = this,
            sdk = sdk,
            store = store,
            authSessionManager = auth,
        )
        // Use coordinator with known state through FakeSdk path:
        // start() generates random state; read it from store after start.
        controller.authorization.start()
        val pending = store.read()!!
        val notice = async { controller.notices.first { it == "登录成功" } }
        yield()
        controller.authorization.onAuthorizationResponse(0, pending.state, "wx-auth-code")
        advanceUntilIdle()
        assertEquals("登录成功", notice.await())
        assertEquals(1, authRepo.loginCalls.get())
        assertEquals("wx-auth-code", authRepo.lastCode)
        assertTrue(auth.state.value is AuthState.LoggedIn)
        assertTrue(AccessTokenHolder.hasToken())
        assertEquals(WeChatServerLoginPhase.Success, controller.serverLoginPhase.value)
    }

    @Test
    fun failedServerLoginDoesNotKeepToken() = runTest {
        authRepo.loginResult = AuthActionResultWithSession.ServerError(40005, "bad code")
        val sdk = FakeSdk(WeChatSdkAvailability.Ready)
        val store = InMemoryPendingWeChatAuthorizationStore()
        val controller = WeChatLoginController(
            scope = this,
            sdk = sdk,
            store = store,
            authSessionManager = auth,
        )
        controller.authorization.start()
        val pending = store.read()!!
        controller.authorization.onAuthorizationResponse(0, pending.state, "bad")
        advanceUntilIdle()
        assertTrue(controller.serverLoginPhase.value is WeChatServerLoginPhase.Failed)
        assertTrue(auth.state.value is AuthState.LoggedOut)
        assertFalse(AccessTokenHolder.hasToken())
    }

    private class FakeSdk(
        private val availability: WeChatSdkAvailability,
    ) : WeChatSdkBridge {
        var sendCalled = false
            private set
        override fun prepare(): WeChatSdkAvailability = availability
        override fun sendAuthorization(scope: String, state: String): Boolean {
            sendCalled = true
            return availability == WeChatSdkAvailability.Ready
        }
        override fun release() = Unit
    }

    private class FakeAuthRepository : AuthRepository {
        val loginCalls = AtomicInteger()
        var lastCode: String? = null
        var loginResult: AuthActionResultWithSession = AuthActionResultWithSession.Success(
            AuthLoginSession(
                accessToken = "token-saved",
                tokenType = "Bearer",
                expiresAt = null,
                userId = 9L,
                appCode = "pet_translator",
            ),
        )

        override suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession {
            loginCalls.incrementAndGet()
            lastCode = code
            return loginResult
        }

        override suspend fun fetchMe(): AuthMeResult =
            AuthMeResult.Success(AuthUserProfile(9L, "pet_translator", "ACTIVE"))

        override suspend fun logout(): AuthActionResult = AuthActionResult.Success
        override suspend fun deleteAccount(): AuthActionResult = AuthActionResult.Success
    }
}
