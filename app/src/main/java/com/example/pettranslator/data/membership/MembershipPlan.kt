package com.example.pettranslator.data.membership

/**
 * DTO for GET /membership/plans. Kept for API layer / later order flows.
 * VIP UI in S2.1 uses the local client catalog and does not load this at runtime.
 */
data class MembershipPlan(
    val planCode: String,
    val displayName: String,
    val priceFen: Int,
    val priceDisplay: String,
    val durationDays: Int?,
    val isLifetime: Boolean,
) {
    companion object {
        private val preferredOrder = listOf(
            MembershipPlanCodes.MONTHLY,
            MembershipPlanCodes.YEARLY,
            MembershipPlanCodes.LIFETIME,
        )

        fun sortCatalog(plans: List<MembershipPlan>): List<MembershipPlan> =
            plans.sortedBy { plan ->
                val index = preferredOrder.indexOf(plan.planCode)
                if (index >= 0) index else preferredOrder.size
            }
    }
}
