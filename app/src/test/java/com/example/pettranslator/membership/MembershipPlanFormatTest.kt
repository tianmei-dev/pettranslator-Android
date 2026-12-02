package com.example.pettranslator.membership

import com.example.pettranslator.data.membership.MembershipPlan
import org.junit.Assert.assertEquals
import org.junit.Test

class MembershipPlanFormatTest {
    @Test
    fun sortsCatalogInMonthlyYearlyLifetimeOrder() {
        val plans = listOf(
            MembershipPlan("LIFETIME", "永久", 3990, "39.90", null, true),
            MembershipPlan("MONTHLY", "月", 690, "6.90", 30, false),
            MembershipPlan("YEARLY", "年", 1990, "19.90", 365, false),
        )
        assertEquals(
            listOf("MONTHLY", "YEARLY", "LIFETIME"),
            MembershipPlan.sortCatalog(plans).map { it.planCode },
        )
    }
}
