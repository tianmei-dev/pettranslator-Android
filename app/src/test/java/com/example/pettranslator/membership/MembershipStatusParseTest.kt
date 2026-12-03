package com.example.pettranslator.membership

import com.example.pettranslator.core.MembershipVipAdapter
import com.example.pettranslator.data.membership.MembershipQueryResult
import com.example.pettranslator.data.membership.MembershipStatusSnapshot
import com.example.pettranslator.data.membership.RemoteMembershipStatusRepository
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MembershipStatusParseTest {
    @Test
    fun activeYearlySnapshotIsEffectiveVip() {
        val snapshot = MembershipStatusSnapshot(
            status = MembershipStatusSnapshot.STATUS_ACTIVE,
            planType = "YEARLY",
            contributingPlanTypes = listOf("YEARLY"),
            isLifetime = false,
            membershipStartedAt = Instant.parse("2026-01-01T00:00:00Z"),
            membershipExpiresAt = Instant.parse("2027-01-01T00:00:00Z"),
            serverTime = Instant.parse("2026-01-01T00:00:00Z"),
            activeGrantCount = 1,
        )
        assertTrue(snapshot.isEffectiveVip)
        assertEquals(
            MembershipVipAdapter.VipSignal.Active,
            MembershipVipAdapter.toVipSignal(MembershipQueryResult.Success(snapshot)),
        )
        assertEquals(true, MembershipVipAdapter.toConfirmedVipActive(MembershipQueryResult.Success(snapshot)))
    }

    @Test
    fun noneStatusIsNotEffectiveVip() {
        val snapshot = MembershipStatusSnapshot(
            status = MembershipStatusSnapshot.STATUS_NONE,
            planType = null,
            contributingPlanTypes = emptyList(),
            isLifetime = false,
            membershipStartedAt = null,
            membershipExpiresAt = null,
            serverTime = Instant.parse("2026-01-01T00:00:00Z"),
            activeGrantCount = 0,
        )
        assertFalse(snapshot.isEffectiveVip)
        assertEquals(
            MembershipVipAdapter.VipSignal.Inactive,
            MembershipVipAdapter.toVipSignal(MembershipQueryResult.Success(snapshot)),
        )
        assertEquals(false, MembershipVipAdapter.toConfirmedVipActive(MembershipQueryResult.Success(snapshot)))
    }

    @Test
    fun failuresDoNotGrantVip() {
        assertNull(MembershipVipAdapter.toConfirmedVipActive(MembershipQueryResult.NotLoggedIn))
        assertNull(
            MembershipVipAdapter.toConfirmedVipActive(
                MembershipQueryResult.Unauthorized("未授权"),
            ),
        )
        assertNull(
            MembershipVipAdapter.toConfirmedVipActive(
                MembershipQueryResult.NetworkFailure("timeout"),
            ),
        )
        assertNull(
            MembershipVipAdapter.toConfirmedVipActive(
                MembershipQueryResult.ServerError(50000, "internal"),
            ),
        )
        assertEquals(
            MembershipVipAdapter.VipSignal.Unknown,
            MembershipVipAdapter.toVipSignal(MembershipQueryResult.NotLoggedIn),
        )
    }

    @Test
    fun repositorySkipsRequestWithoutToken() = runBlocking {
        val repo = RemoteMembershipStatusRepository(
            httpClient = OkHttpClient(),
            tokenSource = { null },
        )
        assertEquals(MembershipQueryResult.NotLoggedIn, repo.fetchMyMembership())
    }
}
