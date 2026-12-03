package com.example.pettranslator.auth

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Persists auth session fields with Keystore-backed encryption. */
interface SecureTokenStore {
    fun readSession(): PersistedAuthSession?
    fun writeSession(session: PersistedAuthSession)
    fun clear()
}

data class PersistedAuthSession(
    val accessToken: String,
    val tokenType: String,
    val expiresAtEpochMs: Long?,
    val userId: Long,
    val appCode: String,
)

class EncryptedSecureTokenStore(context: Context) : SecureTokenStore {
    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        PREFS_NAME,
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    override fun readSession(): PersistedAuthSession? {
        val token = prefs.getString(KEY_ACCESS_TOKEN, null)?.trim().orEmpty()
        if (token.isEmpty()) return null
        val userId = prefs.getLong(KEY_USER_ID, -1L)
        val appCode = prefs.getString(KEY_APP_CODE, null)?.trim().orEmpty()
        if (userId <= 0L || appCode.isEmpty()) return null
        val tokenType = prefs.getString(KEY_TOKEN_TYPE, "Bearer")?.trim().orEmpty().ifBlank { "Bearer" }
        val expires = if (prefs.contains(KEY_EXPIRES_AT)) prefs.getLong(KEY_EXPIRES_AT, 0L) else null
        return PersistedAuthSession(
            accessToken = token,
            tokenType = tokenType,
            expiresAtEpochMs = expires,
            userId = userId,
            appCode = appCode,
        )
    }

    override fun writeSession(session: PersistedAuthSession) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_TOKEN_TYPE, session.tokenType)
            .putLong(KEY_USER_ID, session.userId)
            .putString(KEY_APP_CODE, session.appCode)
            .apply {
                if (session.expiresAtEpochMs != null) {
                    putLong(KEY_EXPIRES_AT, session.expiresAtEpochMs)
                } else {
                    remove(KEY_EXPIRES_AT)
                }
            }
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "pettranslator_secure_auth"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_TOKEN_TYPE = "token_type"
        private const val KEY_EXPIRES_AT = "expires_at_epoch_ms"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_APP_CODE = "app_code"
    }
}

/** In-memory store for unit tests. */
class InMemorySecureTokenStore : SecureTokenStore {
    @Volatile
    private var session: PersistedAuthSession? = null

    override fun readSession(): PersistedAuthSession? = session

    override fun writeSession(session: PersistedAuthSession) {
        this.session = session
    }

    override fun clear() {
        session = null
    }
}
