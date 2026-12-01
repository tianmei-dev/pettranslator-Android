package com.example.pettranslator

import com.example.pettranslator.core.Feature
import com.example.pettranslator.core.FreeUsageStore
import com.example.pettranslator.core.LocalFeatureAccessManager
import com.example.pettranslator.core.VipStatusProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeatureAccessManagerTest {
    private val translation = Feature.RecordingTranslation
    private val voice = Feature.HumanVoice

    @Test fun concurrentStartsReserveOnlyOneFreeAttemptAndCancellationReturnsIt() = runTest {
        val store = MemoryUsage()
        val access = LocalFeatureAccessManager(store, Membership(), backgroundScope)
        val attempts = List(16) { async { access.startAttempt(translation) } }.awaitAll().filterNotNull()
        val first = attempts.single()
        assertFalse(access.isEligible(translation))
        first.cancel()
        assertFalse(first.complete())
        assertEquals(emptySet<Feature>(), store.used.value)
        assertNotNull(access.startAttempt(translation))
        assertNotNull(access.startAttempt(voice))
    }

    @Test fun successfulResultsAreChargedOnceAndSurviveManagerRecreationIndependently() = runTest {
        val store = MemoryUsage()
        val membership = Membership()
        val access = LocalFeatureAccessManager(store, membership, backgroundScope)
        val attempt = requireNotNull(access.startAttempt(translation))
        val acknowledgements = List(8) { async { attempt.complete() } }.awaitAll()
        assertTrue(acknowledgements.all { it })
        assertEquals(1, store.charges)
        assertTrue(access.canPlayResult(translation))

        val reopened = LocalFeatureAccessManager(store, membership, backgroundScope)
        assertNull(reopened.startAttempt(translation))
        assertTrue(reopened.isEligible(voice))
        assertTrue(requireNotNull(reopened.startAttempt(voice)).complete())
        assertEquals(setOf(translation, voice), store.used.value)
        assertTrue(reopened.canPlayResult(voice))
    }

    @Test fun vipLeavesFreeUsageIntactAndPreviewRulesUseSoundIds() = runTest {
        val store = MemoryUsage()
        val membership = Membership()
        val access = LocalFeatureAccessManager(store, membership, backgroundScope)
        val soundIds = listOf("cat", "dog").flatMap { pet ->
            listOf("call", "sit", "paw", "praise", "meal").map { "${pet}_$it" }
        }
        assertEquals(listOf("cat_call", "cat_praise", "dog_call", "dog_praise"), soundIds.filter(access::canPreview))
        assertFalse(access.canPreview("快来"))
        membership.isActive.value = true
        repeat(3) {
            for (feature in Feature.entries) {
                assertTrue(access.isEligible(feature))
                assertTrue(requireNotNull(access.startAttempt(feature)).complete())
            }
        }
        assertTrue(soundIds.all(access::canPreview))
        assertEquals(0, store.charges)
        membership.isActive.value = false
        assertTrue(access.isEligible(translation))
        assertTrue(access.isEligible(voice))
    }

    private class Membership : VipStatusProvider {
        override val isActive = MutableStateFlow(false)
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
