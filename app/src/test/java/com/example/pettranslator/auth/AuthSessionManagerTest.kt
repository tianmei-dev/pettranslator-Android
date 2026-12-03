package com.example.pettranslator.auth

import com.example.pettranslator.data.auth.AuthActionResult
import com.example.pettranslator.data.auth.AuthActionResultWithSession
import com.example.pettranslator.data.auth.AuthLoginSession
import com.example.pettranslator.data.auth.AuthMeResult
import com.example.pettranslator.data.auth.AuthRepository
import com.example.pettranslator.data.auth.AuthState
import com.example.pettranslator.data.auth.AuthUserProfile
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthSessionManagerTest {
    private lateinit var store: InMemorySecureTokenStore
    private lateinit var api: FakeAuthRepository
    private lateinit var manager: AuthSessionManager

    @Before
    fun setUp() {
        AccessTokenHolder.clear()
        AccessTokenHolder.bindStore(nullStoreClearOnly())
        store = InMemorySecureTokenStore()
        api = FakeAuthRepository()
        manager = AuthSessionManager(api, store)
        AccessTokenHolder.bindStore(store)
        AccessTokenHolder.clear()
    }

    @Test
    fun restoreWithoutTokenIsLoggedOut() {
        assertEquals(AuthState.LoggedOut, manager.restore())
        assertFalse(AccessTokenHolder.hasToken())
    }

    @Test
    fun acceptLoginPersistsAndRestores() {
        manager.acceptLoginSession(sampleSession("token-a"))
        assertTrue(AccessTokenHolder.hasToken())
        assertEquals("token-a", AccessTokenHolder.get())
        assertTrue(manager.state.value is AuthState.LoggedIn)

        AccessTokenHolder.bindStore(store)
        AccessTokenHolder.clear()
        // clear() wiped store; rewrite via accept again then restore path:
        manager.acceptLoginSession(sampleSession("token-b"))
        val restored = AuthSessionManager(api, store).also {
            AccessTokenHolder.bindStore(store)
        }
        assertEquals(AuthState.LoggedIn(42L, "pet_translator", null), restored.restore())
        assertEquals("token-b", AccessTokenHolder.get())
    }

    @Test
    fun clearRemovesPersistedToken() {
        manager.acceptLoginSession(sampleSession("token-c"))
        AccessTokenHolder.clear()
        assertNull(store.readSession())
        assertFalse(AccessTokenHolder.hasToken())
    }

    @Test
    fun logoutSuccessClearsLocalAuth() = runBlocking {
        manager.acceptLoginSession(sampleSession("token-d"))
        api.logoutResult = AuthActionResult.Success
        assertEquals(AuthActionResult.Success, manager.logout())
        assertFalse(AccessTokenHolder.hasToken())
        assertNull(store.readSession())
        assertEquals(AuthState.LoggedOut, manager.state.value)
    }

    @Test
    fun logoutNetworkFailureKeepsLocalAuth() = runBlocking {
        manager.acceptLoginSession(sampleSession("token-e"))
        api.logoutResult = AuthActionResult.NetworkFailure("timeout")
        val result = manager.logout()
        assertTrue(result is AuthActionResult.NetworkFailure)
        assertEquals("token-e", AccessTokenHolder.get())
        assertTrue(manager.state.value is AuthState.LoggedIn)
    }

    @Test
    fun deleteAccountFailureKeepsLocalAuth() = runBlocking {
        manager.acceptLoginSession(sampleSession("token-f"))
        api.deleteResult = AuthActionResult.ServerError(40016, "pending order")
        val result = manager.deleteAccount()
        assertTrue(result is AuthActionResult.ServerError)
        assertEquals("token-f", AccessTokenHolder.get())
        assertTrue(manager.state.value is AuthState.LoggedIn)
    }

    @Test
    fun deleteAccountSuccessClearsLocalAuth() = runBlocking {
        manager.acceptLoginSession(sampleSession("token-g"))
        api.deleteResult = AuthActionResult.Success
        assertEquals(AuthActionResult.Success, manager.deleteAccount())
        assertFalse(AccessTokenHolder.hasToken())
        assertEquals(AuthState.LoggedOut, manager.state.value)
    }

    private fun sampleSession(token: String) = AuthLoginSession(
        accessToken = token,
        tokenType = "Bearer",
        expiresAt = Instant.parse("2026-12-10T00:00:00Z"),
        userId = 42L,
        appCode = "pet_translator",
    )

    private fun nullStoreClearOnly(): SecureTokenStore = object : SecureTokenStore {
        override fun readSession(): PersistedAuthSession? = null
        override fun writeSession(session: PersistedAuthSession) = Unit
        override fun clear() = Unit
    }

    private class FakeAuthRepository : AuthRepository {
        var logoutResult: AuthActionResult = AuthActionResult.Success
        var deleteResult: AuthActionResult = AuthActionResult.Success

        override suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession =
            AuthActionResultWithSession.ServerError(-1, "unused")

        override suspend fun fetchMe(): AuthMeResult =
            AuthMeResult.Success(AuthUserProfile(1, "pet_translator", "ACTIVE"))

        override suspend fun logout(): AuthActionResult = logoutResult

        override suspend fun deleteAccount(): AuthActionResult = deleteResult
    }
}
