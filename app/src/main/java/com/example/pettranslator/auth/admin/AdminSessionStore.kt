package com.example.pettranslator.auth.admin

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.time.Instant

interface AdminSessionStore {
    fun read(): AdminCredential?
    fun write(session: AdminCredential)
    fun clear()
}

/**
 * Encrypted admin session. Separate prefs namespace from WeChat [com.example.pettranslator.auth.EncryptedSecureTokenStore].
 */
class EncryptedAdminSessionStore(context: Context) : AdminSessionStore {
    private val prefs = EncryptedSharedPreferences.create(
        context.applicationContext,
        PREFS_NAME,
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    override fun read(): AdminCredential? {
        val token = prefs.getString(KEY_ACCESS_TOKEN, null)?.trim().orEmpty()
        if (token.isEmpty()) return null
        val username = prefs.getString(KEY_USERNAME, null)?.trim().orEmpty()
        val appCode = prefs.getString(KEY_APP_CODE, null)?.trim().orEmpty()
        if (username.isEmpty() || appCode.isEmpty()) return null
        val expiresAt = if (prefs.contains(KEY_EXPIRES_AT)) {
            Instant.ofEpochMilli(prefs.getLong(KEY_EXPIRES_AT, 0L))
        } else {
            return null
        }
        val tokenType = prefs.getString(KEY_TOKEN_TYPE, "Bearer")?.trim().orEmpty().ifBlank { "Bearer" }
        return AdminCredential(
            accessToken = token,
            tokenType = tokenType,
            expiresAt = expiresAt,
            username = username,
            appCode = appCode,
        )
    }

    override fun write(session: AdminCredential) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_TOKEN_TYPE, session.tokenType)
            .putLong(KEY_EXPIRES_AT, session.expiresAt.toEpochMilli())
            .putString(KEY_USERNAME, session.username)
            .putString(KEY_APP_CODE, session.appCode)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "pettranslator_secure_admin"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_TOKEN_TYPE = "token_type"
        const val KEY_EXPIRES_AT = "expires_at_epoch_ms"
        const val KEY_USERNAME = "username"
        const val KEY_APP_CODE = "app_code"
    }
}

class InMemoryAdminSessionStore : AdminSessionStore {
    @Volatile private var value: AdminCredential? = null
    override fun read() = value
    override fun write(session: AdminCredential) {
        value = session
    }
    override fun clear() {
        value = null
    }
}
