package com.example.pettranslator.data.auth

interface AuthRepository {
    /** Exchange WeChat OAuth code for a session. Not invoked by UI in S2.3.1. */
    suspend fun loginWithWechatCode(code: String): AuthActionResultWithSession

    suspend fun fetchMe(): AuthMeResult

    suspend fun logout(): AuthActionResult

    suspend fun deleteAccount(): AuthActionResult
}

sealed class AuthActionResultWithSession {
    data class Success(val session: AuthLoginSession) : AuthActionResultWithSession()
    data class NetworkFailure(val message: String) : AuthActionResultWithSession()
    data class ServerError(val code: Int, val message: String) : AuthActionResultWithSession()
}

sealed class AuthMeResult {
    data class Success(val profile: AuthUserProfile) : AuthMeResult()
    data object NotLoggedIn : AuthMeResult()
    data class Unauthorized(val message: String) : AuthMeResult()
    data class NetworkFailure(val message: String) : AuthMeResult()
    data class ServerError(val code: Int, val message: String) : AuthMeResult()
}
