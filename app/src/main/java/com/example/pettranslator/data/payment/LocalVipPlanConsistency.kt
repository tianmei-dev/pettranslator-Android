package com.example.pettranslator.data.payment

import com.example.pettranslator.data.membership.MembershipPlan
import com.example.pettranslator.data.membership.MembershipPlanCodes

/**
 * Local VIP catalog used for display and pre-order consistency checks.
 * Server `/membership/plans` must match these fields; it never overrides VIP UI prices.
 */
object LocalVipPlanConsistency {
    data class LocalPlan(
        val planCode: String,
        val priceFen: Int,
        val durationDays: Int?,
        val isLifetime: Boolean,
    )

    val catalog: List<LocalPlan> = listOf(
        LocalPlan(MembershipPlanCodes.MONTHLY, 690, 30, false),
        LocalPlan(MembershipPlanCodes.YEARLY, 1990, 365, false),
        LocalPlan(MembershipPlanCodes.LIFETIME, 3990, null, true),
    )

    fun localOf(planCode: String): LocalPlan? = catalog.firstOrNull { it.planCode == planCode }

    fun matchesServer(local: LocalPlan, server: MembershipPlan): Boolean =
        local.planCode == server.planCode &&
            local.priceFen == server.priceFen &&
            local.durationDays == server.durationDays &&
            local.isLifetime == server.isLifetime

    /**
     * Server ACTIVE list (already filtered by repository) must contain an exact match
     * for the selected local plan before create-order is allowed.
     */
    fun findConsistentServerPlan(
        planCode: String,
        serverPlans: List<MembershipPlan>,
    ): MembershipPlan? {
        val local = localOf(planCode) ?: return null
        val server = serverPlans.firstOrNull { it.planCode == planCode } ?: return null
        return server.takeIf { matchesServer(local, it) }
    }
}
