package com.example.pettranslator.auth.wechat

import android.content.Context

class SharedPreferencesWeChatAuthorizationStore(context: Context) : PendingWeChatAuthorizationStore {
    private val preferences = context.applicationContext
        .getSharedPreferences("wechat_pending_authorization", Context.MODE_PRIVATE)

    override fun read(): PendingWeChatAuthorization? {
        val nonce = preferences.getString("state", null) ?: return null
        return PendingWeChatAuthorization(nonce, preferences.getLong("created_at_millis", 0))
    }

    override fun save(pending: PendingWeChatAuthorization): Boolean =
        preferences.edit()
            .putString("state", pending.state)
            .putLong("created_at_millis", pending.createdAtMillis)
            .commit()

    override fun clear(): Boolean = preferences.edit().clear().commit()
}

class InMemoryPendingWeChatAuthorizationStore : PendingWeChatAuthorizationStore {
    @Volatile private var value: PendingWeChatAuthorization? = null
    override fun read() = value
    override fun save(pending: PendingWeChatAuthorization): Boolean {
        value = pending
        return true
    }
    override fun clear(): Boolean {
        value = null
        return true
    }
}
