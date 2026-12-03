package com.example.pettranslator.data.auth

import java.time.Instant

/** Server LoginResponse from POST /auth/wechat/login. */
data class AuthLoginSession(
    val accessToken: String,
    val tokenType: String,
    val expiresAt: Instant?,
    val userId: Long,
    val appCode: String,
)

/** Server MeResponse from GET /auth/me. */
data class AuthUserProfile(
    val userId: Long,
    val appCode: String,
    val status: String,
)

sealed class AuthState {
    data object LoggedOut : AuthState()
    data class LoggedIn(
        val userId: Long,
        val appCode: String,
        val status: String?,
    ) : AuthState()
    data object SessionInvalid : AuthState()
}

sealed class AuthActionResult {
    data object Success : AuthActionResult()
    data object NotLoggedIn : AuthActionResult()
    data class Unauthorized(val message: String) : AuthActionResult()
    data class NetworkFailure(val message: String) : AuthActionResult()
    data class ServerError(val code: Int, val message: String) : AuthActionResult()
}
