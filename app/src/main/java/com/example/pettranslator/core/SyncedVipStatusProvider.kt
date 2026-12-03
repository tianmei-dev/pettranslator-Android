package com.example.pettranslator.core

import com.example.pettranslator.data.membership.MembershipQueryResult
import com.example.pettranslator.data.membership.MembershipStatusSnapshot
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single VipStatusProvider backed by confirmed `/membership/me` results.
 *
 * - Confirmed ACTIVE / inactive always update [isActive].
 * - NotLoggedIn / Unauthorized clear VIP immediately.
 * - Network / server errors keep a **bounded** prior confirmation for the same user;
 *   never grant VIP from Unknown, never touch free-usage storage.
 */
class SyncedVipStatusProvider(
    enableDebugOverride: Boolean,
    private val clock: () -> Instant = Instant::now,
    private val maxOfflineCache: Duration = DEFAULT_MAX_OFFLINE,
) : VipStatusProvider {
    private val remoteActive = MutableStateFlow(false)
    private val adminActive = MutableStateFlow(false)
    private val debugActive = MutableStateFlow(false)
    private val mutableActive = MutableStateFlow(false)
    override val isActive: StateFlow<Boolean> = mutableActive.asStateFlow()

    /** Confirmed admin session — independent of WeChat membership. Does not touch free-usage. */
    @Synchronized
    fun setAdminActive(active: Boolean) {
        adminActive.value = active
        republish()
    }

    fun isAdminActive(): Boolean = adminActive.value

    @Volatile
    private var cache: ConfirmedCache? = null

    /** Rejects late Success/Unknown applies from older account epochs. */
    private var lastAppliedGeneration: Long = -1L

    val debugOverride: ((Boolean) -> Unit)? =
        if (enableDebugOverride) {
            { enabled ->
                debugActive.value = enabled
                republish()
            }
        } else {
            null
        }

    @Synchronized
    fun clearRemote(generationMark: Long? = null) {
        cache = null
        remoteActive.value = false
        if (generationMark != null) {
            lastAppliedGeneration = maxOf(lastAppliedGeneration, generationMark)
        }
        republish()
    }

    /**
     * Applies a membership query for [userId] at [generation].
     * Stale generations are ignored; logout clears VIP immediately.
     */
    @Synchronized
    fun applyQueryResult(
        result: MembershipQueryResult,
        userId: Long?,
        generation: Long,
    ) {
        when (result) {
            MembershipQueryResult.NotLoggedIn,
            is MembershipQueryResult.Unauthorized,
            -> clearRemote(generation)

            is MembershipQueryResult.Success -> {
                if (generation < lastAppliedGeneration) return
                if (userId == null || userId <= 0L) {
                    clearRemote(generation)
                    return
                }
                lastAppliedGeneration = generation
                val active = result.membership.isEffectiveVip
                cache = ConfirmedCache(
                    userId = userId,
                    generation = generation,
                    active = active,
                    confirmedAt = clock(),
                    membershipExpiresAt = result.membership.membershipExpiresAt,
                    isLifetime = result.membership.isLifetime,
                    snapshot = result.membership,
                )
                remoteActive.value = active
                republish()
            }

            is MembershipQueryResult.NetworkFailure,
            is MembershipQueryResult.ServerError,
            -> {
                if (generation < lastAppliedGeneration) return
                val current = cache
                if (current != null &&
                    userId != null &&
                    current.userId == userId &&
                    current.generation == generation &&
                    isCacheStillValid(current)
                ) {
                    remoteActive.value = current.active
                    republish()
                    return
                }
                if (current != null && !isCacheStillValid(current)) {
                    clearRemote(generation)
                }
                // Otherwise leave remoteActive unchanged (typically false); never upgrade on Unknown.
            }
        }
    }

    /** Drop offline VIP if cache TTL / membership end elapsed (e.g. on resume before refresh). */
    @Synchronized
    fun expireLocalCacheIfNeeded(userId: Long?, generation: Long) {
        val current = cache ?: return
        val stillSameUser = userId != null && current.userId == userId && current.generation == generation
        if (!stillSameUser || !isCacheStillValid(current)) {
            clearRemote()
        }
    }

    @Synchronized
    fun lastSnapshot(): MembershipStatusSnapshot? = cache?.snapshot

    private fun isCacheStillValid(current: ConfirmedCache): Boolean {
        val now = clock()
        if (Duration.between(current.confirmedAt, now) > maxOfflineCache) return false
        if (!current.active) return true
        if (current.isLifetime) return true
        val ends = current.membershipExpiresAt ?: return true
        return now.isBefore(ends)
    }

    private fun republish() {
        mutableActive.value = remoteActive.value || adminActive.value || debugActive.value
    }

    private data class ConfirmedCache(
        val userId: Long,
        val generation: Long,
        val active: Boolean,
        val confirmedAt: Instant,
        val membershipExpiresAt: Instant?,
        val isLifetime: Boolean,
        val snapshot: MembershipStatusSnapshot,
    )

    companion object {
        val DEFAULT_MAX_OFFLINE: Duration = Duration.ofHours(6)
    }
}
