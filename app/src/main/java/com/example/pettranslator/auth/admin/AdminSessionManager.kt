package com.example.pettranslator.auth.admin

import com.example.pettranslator.core.SyncedVipStatusProvider
import com.example.pettranslator.network.AuroraApiConfig
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Isolated admin session. Never writes WeChat tokens or membership / payment state.
 * Valid admin grants full VIP via [SyncedVipStatusProvider.setAdminActive].
 */
class AdminSessionManager(
    private val repository: AdminAuthRepository,
    private val store: AdminSessionStore,
    private val vipStatus: SyncedVipStatusProvider,
    private val scope: CoroutineScope,
    private val privacyAllowed: () -> Boolean,
    private val wallClock: () -> Instant = Instant::now,
    private val maxOfflineAfterConfirm: Duration = Duration.ofHours(6),
) {
    private val mutex = Mutex()
    private var credential: AdminCredential? = null
    private var expiryJob: Job? = null
    private var lastOnlineConfirmAt: Instant? = null

    private val mutableState = MutableStateFlow<AdminSession>(AdminSession.Inactive)
    val state: StateFlow<AdminSession> = mutableState.asStateFlow()

    fun isActive(): Boolean = mutableState.value is AdminSession.Active

    fun restore() {
        scope.launch { restoreOrValidate() }
    }

    fun revalidate() {
        scope.launch { restoreOrValidate() }
    }

    suspend fun login(username: String, password: String): AdminLoginResult {
        val trimmed = username.trim()
        if (trimmed.isEmpty() || password.isEmpty()) return AdminLoginResult.InvalidCredentials
        if (!privacyAllowed()) return AdminLoginResult.ServiceUnavailable
        return when (val result = repository.login(trimmed, password)) {
            is AdminAuthApiResult.Ok -> {
                if (result.value.appCode != AuroraApiConfig.APP_CODE) {
                    return AdminLoginResult.AppMismatch
                }
                mutex.withLock { persist(result.value) }
                AdminLoginResult.Success(
                    AdminSession.Active(
                        username = result.value.username,
                        expiresAt = result.value.expiresAt,
                        appCode = result.value.appCode,
                    ),
                )
            }
            is AdminAuthApiResult.Failed -> when (result.code) {
                40018 -> AdminLoginResult.InvalidCredentials
                40019 -> AdminLoginResult.AccountDisabled
                42902 -> AdminLoginResult.RateLimited
                40301 -> AdminLoginResult.AppMismatch
                else -> AdminLoginResult.ServiceUnavailable
            }
        }
    }

    fun logout() {
        val previous = credential
        clearLocal()
        if (previous != null) {
            scope.launch {
                try {
                    repository.logout(previous.accessToken)
                } catch (_: Exception) {
                    // Local clear already committed.
                }
            }
        }
    }

    fun clearLocal() {
        expiryJob?.cancel()
        credential = null
        lastOnlineConfirmAt = null
        try {
            store.clear()
        } catch (_: Exception) {
            // Still drop in-memory session.
        }
        mutableState.value = AdminSession.Inactive
        vipStatus.setAdminActive(false)
    }

    private suspend fun restoreOrValidate() {
        if (!privacyAllowed()) {
            clearLocal()
            return
        }
        mutex.withLock {
            if (credential == null) {
                val saved = try {
                    store.read()
                } catch (_: Exception) {
                    null
                }
                if (saved == null) {
                    publishInactive()
                    return
                }
                if (!wallClock().isBefore(saved.expiresAt) || saved.appCode != AuroraApiConfig.APP_CODE) {
                    clearLocalLocked()
                    return
                }
                credential = saved
            }
            val current = credential ?: run {
                publishInactive()
                return
            }
            if (!wallClock().isBefore(current.expiresAt)) {
                clearLocalLocked()
                return
            }
            // Soft offline expiry: without recent online confirm, do not keep admin forever until JWT end.
            val confirmed = lastOnlineConfirmAt
            if (confirmed != null &&
                Duration.between(confirmed, wallClock()) > maxOfflineAfterConfirm &&
                mutableState.value is AdminSession.Active
            ) {
                // Still try me(); if network fails below, clear rather than extend indefinitely.
            }
            publishActive(current)
        }
        val token = credential?.accessToken ?: return
        when (val me = repository.me(token)) {
            is AdminAuthApiResult.Ok -> {
                if (me.value.appCode != AuroraApiConfig.APP_CODE) {
                    clearLocal()
                    return
                }
                if (me.value.role.isNotBlank() && me.value.role != "ADMIN") {
                    clearLocal()
                    return
                }
                mutex.withLock {
                    val current = credential ?: return
                    lastOnlineConfirmAt = wallClock()
                    val updated = current.copy(username = me.value.username, appCode = me.value.appCode)
                    credential = updated
                    try {
                        store.write(updated)
                    } catch (_: Exception) {
                        // Keep memory session.
                    }
                    publishActive(updated)
                }
            }
            is AdminAuthApiResult.Failed -> {
                if (me.invalidSession) {
                    clearLocal()
                    return
                }
                // Network / transient: keep only if not past expiresAt and within offline window after last confirm.
                val current = credential ?: return
                if (!wallClock().isBefore(current.expiresAt)) {
                    clearLocal()
                    return
                }
                val confirmed = lastOnlineConfirmAt
                if (confirmed == null || Duration.between(confirmed, wallClock()) > maxOfflineAfterConfirm) {
                    clearLocal()
                    return
                }
                mutex.withLock { publishActive(current) }
            }
        }
    }

    private fun persist(value: AdminCredential) {
        credential = value
        lastOnlineConfirmAt = wallClock()
        try {
            store.write(value)
        } catch (_: Exception) {
            // Memory session still used.
        }
        publishActive(value)
    }

    private fun clearLocalLocked() {
        expiryJob?.cancel()
        credential = null
        lastOnlineConfirmAt = null
        try {
            store.clear()
        } catch (_: Exception) {
        }
        mutableState.value = AdminSession.Inactive
        vipStatus.setAdminActive(false)
    }

    private fun publishInactive() {
        mutableState.value = AdminSession.Inactive
        vipStatus.setAdminActive(false)
    }

    private fun publishActive(value: AdminCredential) {
        mutableState.value = AdminSession.Active(
            username = value.username,
            expiresAt = value.expiresAt,
            appCode = value.appCode,
        )
        vipStatus.setAdminActive(true)
        scheduleExpiry(value.expiresAt)
    }

    private fun scheduleExpiry(expiresAt: Instant) {
        expiryJob?.cancel()
        expiryJob = scope.launch {
            val delayMs = Duration.between(wallClock(), expiresAt).toMillis().coerceAtLeast(0L)
            delay(delayMs)
            clearLocal()
        }
    }
}
