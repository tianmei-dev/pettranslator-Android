package com.example.pettranslator.core

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Feature { RecordingTranslation, HumanVoice }

fun interface FeatureAccessManager {
    fun canAccess(feature: Feature): Boolean
    suspend fun isEligible(feature: Feature): Boolean = canAccess(feature)
    suspend fun startAttempt(feature: Feature): FeatureAttempt? =
        if (isEligible(feature)) UnmeteredAttempt else null
    fun canPlayResult(feature: Feature): Boolean = canAccess(feature)
    fun canPreview(soundId: String): Boolean = true
}

class DefaultFeatureAccessManager : FeatureAccessManager {
    override fun canAccess(feature: Feature) = true
}

interface FeatureAttempt {
    suspend fun complete(): Boolean
    fun cancel()
}

interface VipStatusProvider {
    val isActive: StateFlow<Boolean>
}

private object UnmeteredAttempt : FeatureAttempt {
    override suspend fun complete() = true
    override fun cancel() = Unit
}

internal interface FreeUsageStore {
    val used: Flow<Set<Feature>>
    suspend fun consume(feature: Feature): Boolean
}

internal data class FeatureAccessState(
    val isVip: Boolean,
    val usedFreeAttempts: Set<Feature>? = null,
) {
    fun hasUnusedFreeAttempt(feature: Feature) = usedFreeAttempts?.contains(feature) == false
}

internal class LocalFeatureAccessManager(
    private val store: FreeUsageStore,
    private val vip: VipStatusProvider,
    scope: CoroutineScope,
) : FeatureAccessManager {
    private val mutex = Mutex()
    private val reservations = ConcurrentHashMap<Feature, FreeAttempt>()

    val state = combine(
        vip.isActive,
        store.used.catch { error -> if (error is IOException) emit(Feature.entries.toSet()) else throw error },
        ::FeatureAccessState,
    ).stateIn(scope, SharingStarted.Eagerly, FeatureAccessState(vip.isActive.value))

    override fun canAccess(feature: Feature): Boolean = vip.isActive.value ||
        (state.value.hasUnusedFreeAttempt(feature) && !reservations.containsKey(feature))

    override suspend fun isEligible(feature: Feature): Boolean = vip.isActive.value || mutex.withLock {
        vip.isActive.value || (!reservations.containsKey(feature) && hasFreeAttempt(feature))
    }

    override suspend fun startAttempt(feature: Feature): FeatureAttempt? = mutex.withLock {
        if (vip.isActive.value) return@withLock UnmeteredAttempt
        if (reservations.containsKey(feature) || !hasFreeAttempt(feature)) return@withLock null
        FreeAttempt(feature).also { reservations[feature] = it }
    }

    override fun canPlayResult(feature: Feature) = true

    override fun canPreview(soundId: String): Boolean = vip.isActive.value || soundId in freePreviews

    private suspend fun hasFreeAttempt(feature: Feature): Boolean = feature !in store.used.first()

    private enum class AttemptState { Active, Committing, Completed, Cancelled }

    private inner class FreeAttempt(private val feature: Feature) : FeatureAttempt {
        private val status = AtomicReference(AttemptState.Active)

        override suspend fun complete(): Boolean = mutex.withLock {
            if (status.get() == AttemptState.Completed) return@withLock true
            if (!status.compareAndSet(AttemptState.Active, AttemptState.Committing)) return@withLock false
            try {
                val accepted = vip.isActive.value || store.consume(feature)
                if (accepted) status.set(AttemptState.Completed)
                accepted
            } finally {
                status.compareAndSet(AttemptState.Committing, AttemptState.Cancelled)
                reservations.remove(feature, this)
            }
        }

        override fun cancel() {
            if (status.compareAndSet(AttemptState.Active, AttemptState.Cancelled)) reservations.remove(feature, this)
        }
    }

    private companion object {
        val freePreviews = setOf("cat_call", "cat_praise", "dog_call", "dog_praise")
    }
}
