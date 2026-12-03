package com.example.pettranslator.auth.admin

import java.time.Instant

/** Persisted admin credential — never includes password. */
data class AdminCredential(
    val accessToken: String,
    val tokenType: String,
    val expiresAt: Instant,
    val username: String,
    val appCode: String,
) {
    override fun toString(): String =
        "AdminCredential(username=$username, appCode=$appCode, expiresAt=$expiresAt, accessToken=[REDACTED])"
}

sealed interface AdminSession {
    data object Inactive : AdminSession
    data class Active(
        val username: String,
        val expiresAt: Instant,
        val appCode: String,
    ) : AdminSession
}

sealed interface AdminLoginResult {
    data class Success(val session: AdminSession.Active) : AdminLoginResult
    data object InvalidCredentials : AdminLoginResult
    data object AccountDisabled : AdminLoginResult
    data object RateLimited : AdminLoginResult
    data object AppMismatch : AdminLoginResult
    data object ServiceUnavailable : AdminLoginResult
}

sealed interface AdminAuthApiResult<out T> {
    data class Ok<T>(val value: T) : AdminAuthApiResult<T>
    data class Failed(val code: Int?, val invalidSession: Boolean) : AdminAuthApiResult<Nothing>
}
