package com.example.pettranslator.core

import com.example.pettranslator.data.membership.MembershipQueryResult
import com.example.pettranslator.data.membership.MembershipStatusSnapshot

/**
 * Maps server membership queries to VIP entitlement signals for [SyncedVipStatusProvider].
 *
 * - [VipSignal.Active] / [VipSignal.Inactive]: confirmed from a successful /membership/me
 * - [VipSignal.Unknown]: not logged in / network / auth / server errors — must not grant VIP
 *   and must not clear local free-usage persistence
 */
object MembershipVipAdapter {
    sealed class VipSignal {
        data object Active : VipSignal()
        data object Inactive : VipSignal()
        data object Unknown : VipSignal()
    }

    fun toVipSignal(result: MembershipQueryResult): VipSignal = when (result) {
        MembershipQueryResult.NotLoggedIn -> VipSignal.Unknown
        is MembershipQueryResult.Unauthorized -> VipSignal.Unknown
        is MembershipQueryResult.NetworkFailure -> VipSignal.Unknown
        is MembershipQueryResult.ServerError -> VipSignal.Unknown
        is MembershipQueryResult.Success ->
            if (result.membership.isEffectiveVip) VipSignal.Active else VipSignal.Inactive
    }

    /** Convenience for future VipStatusProvider wiring; Unknown yields null (keep prior source). */
    fun toConfirmedVipActive(result: MembershipQueryResult): Boolean? = when (toVipSignal(result)) {
        VipSignal.Active -> true
        VipSignal.Inactive -> false
        VipSignal.Unknown -> null
    }

    fun describe(snapshot: MembershipStatusSnapshot): String = buildString {
        append(snapshot.status)
        if (snapshot.isLifetime) append("/lifetime")
        snapshot.membershipExpiresAt?.let { append("/expires=").append(it) }
    }
}
