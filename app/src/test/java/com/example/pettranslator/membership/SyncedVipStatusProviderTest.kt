package com.example.pettranslator.membership

import com.example.pettranslator.core.Feature
import com.example.pettranslator.core.FreeUsageStore
import com.example.pettranslator.core.LocalFeatureAccessManager
import com.example.pettranslator.core.MembershipVipAdapter
import com.example.pettranslator.core.SyncedVipStatusProvider
import com.example.pettranslator.data.membership.MembershipQueryResult
import com.example.pettranslator.data.membership.MembershipRefreshBridge
import com.example.pettranslator.data.membership.MembershipStatusRepository
import com.example.pettranslator.data.membership.MembershipStatusSnapshot
import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncedVipStatusProviderTest {
    private var now = Instant.parse("2026-06-01T00:00:00Z")

    @Test
    fun activeMembershipGrantsVipAndLifetimeDoesNotNeedExpiry() {
        val vip = provider()
        vip.applyQueryResult(success(active = true, lifetime = true, expires = null), userId = 1L, generation = 1L)
        assertTrue(vip.isActive.value)

        vip.applyQueryResult(
            success(active = true, lifetime = false, expires = Instant.parse("2027-01-01T00:00:00Z")),
            userId = 1L,
            generation = 1L,
        )
        assertTrue(vip.isActive.value)
    }

    @Test
    fun inactiveOrExpiredClearsVip() {
        val vip = provider()
        vip.applyQueryResult(
            success(active = true, lifetime = false, expires = Instant.parse("2027-01-01T00:00:00Z")),
            1L,
            1L,
        )
        assertTrue(vip.isActive.value)
        vip.applyQueryResult(
            MembershipQueryResult.Success(
                MembershipStatusSnapshot(
                    status = MembershipStatusSnapshot.STATUS_EXPIRED,
                    planType = "YEARLY",
                    contributingPlanTypes = emptyList(),
                    isLifetime = false,
                    membershipStartedAt = null,
                    membershipExpiresAt = Instant.parse("2026-01-01T00:00:00Z"),
                    serverTime = now,
                    activeGrantCount = 0,
                ),
            ),
            1L,
            1L,
        )
        assertFalse(vip.isActive.value)
    }

    @Test
    fun logoutAndUnauthorizedClearVipImmediately() {
        val vip = provider()
        vip.applyQueryResult(success(active = true, lifetime = true, expires = null), 1L, 1L)
        vip.applyQueryResult(MembershipQueryResult.NotLoggedIn, null, 2L)
        assertFalse(vip.isActive.value)

        vip.applyQueryResult(success(active = true, lifetime = true, expires = null), 1L, 3L)
        vip.applyQueryResult(MembershipQueryResult.Unauthorized("gone"), 1L, 3L)
        assertFalse(vip.isActive.value)
    }

    @Test
    fun networkErrorKeepsBoundedCacheButDoesNotGrantWithoutCache() {
        val vip = provider()
        vip.applyQueryResult(MembershipQueryResult.NetworkFailure("down"), 1L, 1L)
        assertFalse(vip.isActive.value)

        vip.applyQueryResult(
            success(active = true, lifetime = false, expires = Instant.parse("2027-01-01T00:00:00Z")),
            1L,
            1L,
        )
        assertTrue(vip.isActive.value)
        vip.applyQueryResult(MembershipQueryResult.NetworkFailure("down"), 1L, 1L)
        assertTrue(vip.isActive.value)

        now = now.plus(Duration.ofHours(7))
        vip.applyQueryResult(MembershipQueryResult.NetworkFailure("down"), 1L, 1L)
        assertFalse(vip.isActive.value)
    }

    @Test
    fun bridgeInvalidateClearsVipAndRefreshCanRestore() = runTest {
        val vip = provider()
        val result = AtomicReference(success(active = true, lifetime = true, expires = null))
        val repo = object : MembershipStatusRepository {
            override suspend fun fetchMyMembership() = result.get()
        }
        val bridge = MembershipRefreshBridge(repo, vip) { 2L }
        bridge.beginAccountSession(2L)
        bridge.refresh()
        assertTrue(vip.isActive.value)

        bridge.invalidateSession()
        assertFalse(vip.isActive.value)
        bridge.beginAccountSession(2L)
        bridge.refresh()
        assertTrue(vip.isActive.value)
        assertEquals(
            MembershipVipAdapter.VipSignal.Unknown,
            MembershipVipAdapter.toVipSignal(MembershipQueryResult.NetworkFailure("x")),
        )
    }

    @Test
    fun reLoginRestoresVipViaBridgeAndLeavesFreeUsageIntact() = runTest {
        val vip = provider()
        val store = MemoryUsage()
        val access = LocalFeatureAccessManager(store, vip, backgroundScope)
        assertTrue(requireNotNull(access.startAttempt(Feature.RecordingTranslation)).complete())
        assertEquals(1, store.charges)

        val repo = object : MembershipStatusRepository {
            override suspend fun fetchMyMembership() = success(active = true, lifetime = true, expires = null)
        }
        val bridge = MembershipRefreshBridge(repo, vip) { 9L }
        bridge.beginAccountSession(9L)
        bridge.refresh()
        assertTrue(vip.isActive.value)
        assertTrue(access.isEligible(Feature.RecordingTranslation))
        assertTrue(access.isEligible(Feature.HumanVoice))
        assertTrue(access.canPreview("cat_sit"))
        assertEquals(1, store.charges)

        bridge.invalidateSession()
        assertFalse(vip.isActive.value)
        assertEquals(1, store.charges)
        assertTrue(access.canPreview("cat_call"))
        assertFalse(access.canPreview("cat_sit"))

        bridge.beginAccountSession(9L)
        bridge.refresh()
        assertTrue(vip.isActive.value)
        assertEquals(1, store.charges)
    }

    @Test
    fun membershipExpiryOnResumeClearsOfflineVip() {
        val vip = provider()
        vip.applyQueryResult(
            success(active = true, lifetime = false, expires = Instant.parse("2026-06-01T01:00:00Z")),
            1L,
            1L,
        )
        assertTrue(vip.isActive.value)
        now = Instant.parse("2026-06-01T02:00:00Z")
        vip.expireLocalCacheIfNeeded(1L, 1L)
        assertFalse(vip.isActive.value)
    }

    private fun provider() = SyncedVipStatusProvider(
        enableDebugOverride = false,
        clock = { now },
        maxOfflineCache = Duration.ofHours(6),
    )

    private fun success(active: Boolean, lifetime: Boolean, expires: Instant?) =
        MembershipQueryResult.Success(
            MembershipStatusSnapshot(
                status = if (active) MembershipStatusSnapshot.STATUS_ACTIVE else MembershipStatusSnapshot.STATUS_NONE,
                planType = if (lifetime) "LIFETIME" else "YEARLY",
                contributingPlanTypes = if (active) listOf(if (lifetime) "LIFETIME" else "YEARLY") else emptyList(),
                isLifetime = lifetime,
                membershipStartedAt = Instant.parse("2026-01-01T00:00:00Z"),
                membershipExpiresAt = expires,
                serverTime = now,
                activeGrantCount = if (active) 1 else 0,
            ),
        )

    private class MemoryUsage : FreeUsageStore {
        override val used = MutableStateFlow(emptySet<Feature>())
        var charges = 0
            private set

        override suspend fun consume(feature: Feature): Boolean {
            if (feature in used.value) return false
            used.value += feature
            charges++
            return true
        }
    }
}
