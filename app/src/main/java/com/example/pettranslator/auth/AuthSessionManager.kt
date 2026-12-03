package com.example.pettranslator.auth

import com.example.pettranslator.data.auth.AuthActionResult
import com.example.pettranslator.data.auth.AuthActionResultWithSession
import com.example.pettranslator.data.auth.AuthLoginSession
import com.example.pettranslator.data.auth.AuthMeResult
import com.example.pettranslator.data.auth.AuthRepository
import com.example.pettranslator.data.auth.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owns login state, secure token persistence, logout and account deletion.
 * Does not invent tokens or enable remote VIP overrides.
 */
class AuthSessionManager(
    private val authRepository: AuthRepository,
    private val tokenStore: SecureTokenStore,
) {
    private val _state = MutableStateFlow<AuthState>(AuthState.LoggedOut)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    fun restore(): AuthState {
        AccessTokenHolder.bindStore(tokenStore)
        val session = AccessTokenHolder.restoreFromStore()
        val next = if (session == null) {
            AuthState.LoggedOut
        } else {
            AuthState.LoggedIn(
                userId = session.userId,
                appCode = session.appCode,
                status = null,
            )
        }
        _state.value = next
        return next
    }

    /** Persist a real server login session (WeChat code exchange happens elsewhere). */
    fun acceptLoginSession(session: AuthLoginSession) {
        val persisted = PersistedAuthSession(
            accessToken = session.accessToken,
            tokenType = session.tokenType,
            expiresAtEpochMs = session.expiresAt?.toEpochMilli(),
            userId = session.userId,
            appCode = session.appCode,
        )
        AccessTokenHolder.saveSession(persisted)
        _state.value = AuthState.LoggedIn(
            userId = session.userId,
            appCode = session.appCode,
            status = "ACTIVE",
        )
    }

    suspend fun refreshProfile(): AuthMeResult {
        val result = authRepository.fetchMe()
        when (result) {
            AuthMeResult.NotLoggedIn -> _state.value = AuthState.LoggedOut
            is AuthMeResult.Unauthorized -> {
                AccessTokenHolder.clear()
                _state.value = AuthState.SessionInvalid
            }
            is AuthMeResult.Success -> {
                _state.value = AuthState.LoggedIn(
                    userId = result.profile.userId,
                    appCode = result.profile.appCode,
                    status = result.profile.status,
                )
            }
            is AuthMeResult.NetworkFailure, is AuthMeResult.ServerError -> Unit
        }
        return result
    }

    /**
     * Server logout then clear local auth.
     * Network failures do not claim success and keep local session.
     * Unauthorized (already revoked) clears local auth.
     */
    suspend fun logout(): AuthActionResult {
        if (!AccessTokenHolder.hasToken()) {
            _state.value = AuthState.LoggedOut
            return AuthActionResult.NotLoggedIn
        }
        return when (val result = authRepository.logout()) {
            AuthActionResult.Success, is AuthActionResult.Unauthorized -> {
                AccessTokenHolder.clear()
                _state.value = AuthState.LoggedOut
                AuthActionResult.Success
            }
            AuthActionResult.NotLoggedIn -> {
                AccessTokenHolder.clear()
                _state.value = AuthState.LoggedOut
                AuthActionResult.Success
            }
            is AuthActionResult.NetworkFailure -> result
            is AuthActionResult.ServerError -> result
        }
    }

    /**
     * Deletes account only after server confirms success; then clears local auth.
     * Failures keep local auth data.
     */
    suspend fun deleteAccount(): AuthActionResult {
        if (!AccessTokenHolder.hasToken()) {
            return AuthActionResult.NotLoggedIn
        }
        return when (val result = authRepository.deleteAccount()) {
            AuthActionResult.Success -> {
                AccessTokenHolder.clear()
                _state.value = AuthState.LoggedOut
                result
            }
            is AuthActionResult.Unauthorized -> {
                // Server rejected auth; do not treat as successful deletion.
                result
            }
            else -> result
        }
    }

    /** Convenience for future WeChat flow: exchange code then persist. */
    suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession {
        val result = authRepository.loginWithWechatCode(code)
        if (result is AuthActionResultWithSession.Success) {
            acceptLoginSession(result.session)
        }
        return result
    }
}
