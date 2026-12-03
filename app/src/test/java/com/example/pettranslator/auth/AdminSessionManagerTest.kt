package com.example.pettranslator.auth

import com.example.pettranslator.auth.admin.AdminAuthApiResult
import com.example.pettranslator.auth.admin.AdminAuthRepository
import com.example.pettranslator.auth.admin.AdminCredential
import com.example.pettranslator.auth.admin.AdminLoginResult
import com.example.pettranslator.auth.admin.AdminMeProfile
import com.example.pettranslator.auth.admin.AdminSession
import com.example.pettranslator.auth.admin.AdminSessionManager
import com.example.pettranslator.auth.admin.InMemoryAdminSessionStore
import com.example.pettranslator.core.Feature
import com.example.pettranslator.core.FreeUsageStore
import com.example.pettranslator.core.LocalFeatureAccessManager
import com.example.pettranslator.core.SyncedVipStatusProvider
import com.example.pettranslator.privacy.PrivacyGate
import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminSessionManagerTest {
    private var now = Instant.parse("2026-06-01T00:00:00Z")

    @Before
    fun setUp() {
        PrivacyGate.allow()
        now = Instant.parse("2026-06-01T00:00:00Z")
    }

    @Test
    fun wrongCredentialsDoNotGrantVip() = runTest {
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val api = FakeAdminApi(loginResult = AdminAuthApiResult.Failed(40018, false))
        val manager = manager(vip, api)
        val result = manager.login("u", "bad")
        runCurrent()
        assertEquals(AdminLoginResult.InvalidCredentials, result)
        assertFalse(manager.isActive())
        assertFalse(vip.isActive.value)
    }

    @Test
    fun successfulLoginUnlocksAllFeaturesWithoutConsumingFreeUses() = runTest {
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val store = MemoryUsage()
        val access = LocalFeatureAccessManager(store, vip, backgroundScope)
        assertTrue(requireNotNull(access.startAttempt(Feature.RecordingTranslation)).complete())
        assertEquals(1, store.charges)

        val api = FakeAdminApi()
        val manager = manager(vip, api)
        val result = manager.login("admin", "secret")
        runCurrent()
        assertTrue(result is AdminLoginResult.Success)
        assertTrue(manager.isActive())
        assertTrue(vip.isActive.value)
        assertTrue(vip.isAdminActive())
        assertTrue(access.isEligible(Feature.RecordingTranslation))
        assertTrue(access.isEligible(Feature.HumanVoice))
        assertTrue(access.canPreview("cat_sit"))
        assertTrue(requireNotNull(access.startAttempt(Feature.HumanVoice)).complete())
        assertEquals(1, store.charges)
    }

    @Test
    fun logoutRestoresNonAdminPermissionsAndKeepsFreeUsage() = runTest {
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val store = MemoryUsage()
        val access = LocalFeatureAccessManager(store, vip, backgroundScope)
        val manager = manager(vip, FakeAdminApi())
        manager.login("admin", "secret")
        runCurrent()
        assertTrue(vip.isActive.value)
        manager.logout()
        runCurrent()
        assertTrue(manager.state.value is AdminSession.Inactive)
        assertFalse(vip.isAdminActive())
        assertFalse(vip.isActive.value)
        assertTrue(access.canPreview("cat_call"))
        assertFalse(access.canPreview("cat_sit"))
        assertEquals(0, store.charges)
    }

    @Test
    fun networkFailureWithoutRecentConfirmClearsAdmin() = runTest {
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val api = FakeAdminApi()
        val manager = manager(vip, api)
        manager.login("admin", "secret")
        runCurrent()
        assertTrue(vip.isActive.value)

        api.meResult.set(AdminAuthApiResult.Failed(null, invalidSession = false))
        now = now.plus(Duration.ofHours(7))
        manager.revalidate()
        runCurrent()
        assertFalse(manager.isActive())
        assertFalse(vip.isAdminActive())
    }

    @Test
    fun unauthorizedMeClearsAdminImmediately() = runTest {
        val vip = SyncedVipStatusProvider(enableDebugOverride = false)
        val api = FakeAdminApi()
        val manager = manager(vip, api)
        manager.login("admin", "secret")
        runCurrent()
        api.meResult.set(AdminAuthApiResult.Failed(40100, invalidSession = true))
        manager.revalidate()
        runCurrent()
        assertFalse(manager.isActive())
        assertFalse(vip.isActive.value)
    }

    private fun TestScope.manager(
        vip: SyncedVipStatusProvider,
        api: FakeAdminApi,
    ) = AdminSessionManager(
        repository = api,
        store = InMemoryAdminSessionStore(),
        vipStatus = vip,
        scope = backgroundScope,
        privacyAllowed = { PrivacyGate.isGranted() },
        wallClock = { now },
        maxOfflineAfterConfirm = Duration.ofHours(6),
    )

    private class FakeAdminApi(
        var loginResult: AdminAuthApiResult<AdminCredential> = AdminAuthApiResult.Ok(
            AdminCredential(
                accessToken = "admin-token",
                tokenType = "Bearer",
                expiresAt = Instant.parse("2026-06-02T00:00:00Z"),
                username = "admin",
                appCode = "pet_translator",
            ),
        ),
    ) : AdminAuthRepository {
        val meResult = AtomicReference<AdminAuthApiResult<AdminMeProfile>>(
            AdminAuthApiResult.Ok(AdminMeProfile("admin", "pet_translator", "ADMIN")),
        )

        override suspend fun login(username: String, password: String) = loginResult
        override suspend fun me(accessToken: String) = meResult.get()
        override suspend fun logout(accessToken: String) = AdminAuthApiResult.Ok(Unit)
    }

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
