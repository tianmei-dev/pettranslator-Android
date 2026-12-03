package com.example.pettranslator.data.membership

import com.example.pettranslator.core.MembershipVipAdapter
import com.example.pettranslator.core.SyncedVipStatusProvider
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Fetches GET /membership/me and pushes **confirmed** VIP into [SyncedVipStatusProvider] for C1.
 * Free-usage persistence is never touched here.
 */
class MembershipRefreshBridge(
    private val repository: MembershipStatusRepository,
    private val vipStatus: SyncedVipStatusProvider,
    private val currentUserId: () -> Long?,
) {
    private val generation = AtomicLong(0L)

    private val _lastSignal = MutableStateFlow<MembershipVipAdapter.VipSignal?>(null)
    val lastSignal: StateFlow<MembershipVipAdapter.VipSignal?> = _lastSignal.asStateFlow()

    private val _lastSnapshot = MutableStateFlow<MembershipStatusSnapshot?>(null)
    val lastSnapshot: StateFlow<MembershipStatusSnapshot?> = _lastSnapshot.asStateFlow()

    /** Logout / session invalid / account switch: drop VIP immediately and invalidate in-flight applies. */
    fun invalidateSession() {
        val gen = generation.incrementAndGet()
        vipStatus.clearRemote(generationMark = gen)
        _lastSignal.value = MembershipVipAdapter.VipSignal.Unknown
        _lastSnapshot.value = null
    }

    /**
     * Begin a new account session epoch (e.g. login). Clears prior VIP until refresh confirms.
     */
    fun beginAccountSession(userId: Long) {
        check(userId > 0L)
        val gen = generation.incrementAndGet()
        vipStatus.clearRemote(generationMark = gen)
        _lastSignal.value = null
        _lastSnapshot.value = null
    }

    suspend fun refreshAfterFulfilled(): MembershipVipAdapter.VipSignal = refresh()

    suspend fun refresh(): MembershipVipAdapter.VipSignal {
        val gen = generation.get()
        val userId = currentUserId()
        val result = repository.fetchMyMembership()
        if (gen != generation.get()) {
            return MembershipVipAdapter.VipSignal.Unknown
        }
        vipStatus.applyQueryResult(result, userId, gen)
        val signal = MembershipVipAdapter.toVipSignal(result)
        _lastSignal.value = signal
        if (result is MembershipQueryResult.Success) {
            _lastSnapshot.value = result.membership
        }
        return signal
    }

    /** App resume: expire stale offline grants, then refresh when logged in. */
    suspend fun onAppResume() {
        val userId = currentUserId()
        if (userId == null) {
            invalidateSession()
            return
        }
        vipStatus.expireLocalCacheIfNeeded(userId, generation.get())
        refresh()
    }

    fun currentGeneration(): Long = generation.get()
}
