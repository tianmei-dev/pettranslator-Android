package com.example.pettranslator.auth

import com.example.pettranslator.auth.wechat.InMemoryPendingWeChatAuthorizationStore
import com.example.pettranslator.auth.wechat.WeChatAuthorizationCoordinator
import com.example.pettranslator.auth.wechat.WeChatAuthorizationStatus
import com.example.pettranslator.auth.wechat.WeChatSdkAvailability
import com.example.pettranslator.auth.wechat.WeChatSdkBridge
import com.example.pettranslator.auth.wechat.WeChatServerLoginRequest
import com.example.pettranslator.auth.wechat.wechatAuthorizationUserMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeChatAuthorizationCoordinatorTest {
    @Test
    fun emptyAppIdDoesNotLaunchAuthorization() {
        val sdk = FakeSdk(WeChatSdkAvailability.AppIdMissing)
        val store = InMemoryPendingWeChatAuthorizationStore()
        var handedOff = false
        val coordinator = WeChatAuthorizationCoordinator(
            sdk = sdk,
            store = store,
            serverLogin = { handedOff = true },
            consentAllowed = { true },
        )
        coordinator.start()
        assertEquals(WeChatAuthorizationStatus.AppIdMissing, coordinator.status.value)
        assertEquals("微信登录暂未开放", wechatAuthorizationUserMessage(coordinator.status.value))
        assertFalse(sdk.sendCalled)
        assertNull(store.read())
        assertFalse(handedOff)
    }

    @Test
    fun cancelDoesNotHandoffCode() {
        val sdk = FakeSdk(WeChatSdkAvailability.Ready)
        val store = InMemoryPendingWeChatAuthorizationStore()
        var handedOffCode: String? = null
        val coordinator = WeChatAuthorizationCoordinator(
            sdk = sdk,
            store = store,
            serverLogin = { handedOffCode = it.code },
            newState = { "state-a" },
            clock = { 1_000L },
            consentAllowed = { true },
        )
        coordinator.start()
        assertEquals(WeChatAuthorizationStatus.Authorizing, coordinator.status.value)
        coordinator.onAuthorizationResponse(errorCode = -2, callbackState = "state-a", code = "should-not-use")
        assertEquals(WeChatAuthorizationStatus.Cancelled, coordinator.status.value)
        assertNull(handedOffCode)
        assertNull(store.read())
    }

    @Test
    fun successConsumesPendingAndHandsOffOnce() {
        val sdk = FakeSdk(WeChatSdkAvailability.Ready)
        val store = InMemoryPendingWeChatAuthorizationStore()
        val handoffs = mutableListOf<WeChatServerLoginRequest>()
        val coordinator = WeChatAuthorizationCoordinator(
            sdk = sdk,
            store = store,
            serverLogin = { handoffs += it },
            newState = { "state-b" },
            clock = { 2_000L },
            consentAllowed = { true },
        )
        coordinator.start()
        coordinator.onAuthorizationResponse(0, "state-b", "wx-code")
        assertEquals(WeChatAuthorizationStatus.CodeReceived, coordinator.status.value)
        assertEquals(1, handoffs.size)
        assertEquals("wx-code", handoffs.single().code)
        // Replay must not hand off again.
        coordinator.onAuthorizationResponse(0, "state-b", "wx-code-2")
        assertEquals(1, handoffs.size)
        assertTrue(sdk.sendCalled)
    }

    @Test
    fun failedAuthDoesNotHandoff() {
        val sdk = FakeSdk(WeChatSdkAvailability.Ready)
        val store = InMemoryPendingWeChatAuthorizationStore()
        var handedOff = false
        val coordinator = WeChatAuthorizationCoordinator(
            sdk = sdk,
            store = store,
            serverLogin = { handedOff = true },
            newState = { "state-c" },
            clock = { 3_000L },
            consentAllowed = { true },
        )
        coordinator.start()
        coordinator.onAuthorizationResponse(errorCode = -1, callbackState = "state-c", code = null)
        assertEquals(WeChatAuthorizationStatus.Failed, coordinator.status.value)
        assertFalse(handedOff)
    }

    private class FakeSdk(
        private val availability: WeChatSdkAvailability,
    ) : WeChatSdkBridge {
        var sendCalled = false
            private set

        override fun prepare(): WeChatSdkAvailability = availability
        override fun sendAuthorization(scope: String, state: String): Boolean {
            sendCalled = true
            return true
        }
        override fun release() = Unit
    }
}
