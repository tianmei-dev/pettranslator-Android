package com.example.pettranslator.data.membership

import java.time.Instant

/**
 * Server membership snapshot from GET /membership/me
 * ([MembershipMeResponse] on AuroraAppServer).
 */
data class MembershipStatusSnapshot(
    val status: String,
    val planType: String?,
    val contributingPlanTypes: List<String>,
    val isLifetime: Boolean,
    val membershipStartedAt: Instant?,
    val membershipExpiresAt: Instant?,
    val serverTime: Instant?,
    val activeGrantCount: Int,
) {
    /** Effective VIP per server status semantics (ACTIVE only). */
    val isEffectiveVip: Boolean
        get() = status == STATUS_ACTIVE

    companion object {
        const val STATUS_NONE = "NONE"
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_EXPIRED = "EXPIRED"
        const val STATUS_REVOKED = "REVOKED"
    }
}

/**
 * Outcome of querying membership. Failures are never represented as a successful NONE snapshot.
 */
sealed class MembershipQueryResult {
    /** No real login token; request was not sent. */
    data object NotLoggedIn : MembershipQueryResult()

    data class Success(val membership: MembershipStatusSnapshot) : MembershipQueryResult()

    /** HTTP 401 / session invalid — not a confirmed inactive membership. */
    data class Unauthorized(val message: String) : MembershipQueryResult()

    data class NetworkFailure(val message: String) : MembershipQueryResult()

    data class ServerError(val code: Int, val message: String) : MembershipQueryResult()
}
