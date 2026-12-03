package com.example.pettranslator.payment

import com.example.pettranslator.data.membership.MembershipPlan
import com.example.pettranslator.data.membership.MembershipPlanCodes
import com.example.pettranslator.data.payment.LocalVipPlanConsistency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalVipPlanConsistencyTest {
    @Test
    fun localCatalogMatchesRequiredDisplayPrices() {
        assertEquals(
            listOf(
                Triple(MembershipPlanCodes.MONTHLY, 690, false),
                Triple(MembershipPlanCodes.YEARLY, 1990, false),
                Triple(MembershipPlanCodes.LIFETIME, 3990, true),
            ),
            LocalVipPlanConsistency.catalog.map { Triple(it.planCode, it.priceFen, it.isLifetime) },
        )
        assertEquals(30, LocalVipPlanConsistency.localOf(MembershipPlanCodes.MONTHLY)?.durationDays)
        assertEquals(365, LocalVipPlanConsistency.localOf(MembershipPlanCodes.YEARLY)?.durationDays)
        assertNull(LocalVipPlanConsistency.localOf(MembershipPlanCodes.LIFETIME)?.durationDays)
    }

    @Test
    fun matchingServerPlanIsAccepted() {
        val server = listOf(
            MembershipPlan(MembershipPlanCodes.MONTHLY, "月会员", 690, "6.90", 30, false),
            MembershipPlan(MembershipPlanCodes.YEARLY, "年会员", 1990, "19.90", 365, false),
            MembershipPlan(MembershipPlanCodes.LIFETIME, "永久会员", 3990, "39.90", null, true),
        )
        assertNotNull(LocalVipPlanConsistency.findConsistentServerPlan(MembershipPlanCodes.YEARLY, server))
        assertTrue(
            LocalVipPlanConsistency.matchesServer(
                LocalVipPlanConsistency.localOf(MembershipPlanCodes.LIFETIME)!!,
                server.last(),
            ),
        )
    }

    @Test
    fun priceOrDurationDriftBlocksOrder() {
        val drifted = listOf(
            MembershipPlan(MembershipPlanCodes.YEARLY, "年会员", 2990, "29.90", 365, false),
        )
        assertNull(LocalVipPlanConsistency.findConsistentServerPlan(MembershipPlanCodes.YEARLY, drifted))

        val wrongDuration = listOf(
            MembershipPlan(MembershipPlanCodes.MONTHLY, "月会员", 690, "6.90", 31, false),
        )
        assertNull(LocalVipPlanConsistency.findConsistentServerPlan(MembershipPlanCodes.MONTHLY, wrongDuration))

        assertNull(
            LocalVipPlanConsistency.findConsistentServerPlan(
                MembershipPlanCodes.LIFETIME,
                emptyList(),
            ),
        )
    }
}
