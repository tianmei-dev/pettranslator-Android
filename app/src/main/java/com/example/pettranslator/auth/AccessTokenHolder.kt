package com.example.pettranslator.auth

/**
 * Process-wide access-token facade for OkHttp.
 * Memory cache + optional [SecureTokenStore] persistence; never logs token values.
 */
object AccessTokenHolder {
    @Volatile
    private var accessToken: String? = null

    @Volatile
    private var store: SecureTokenStore? = null

    fun bindStore(tokenStore: SecureTokenStore) {
        store = tokenStore
    }

    /** Load token (if any) from secure storage into memory. */
    fun restoreFromStore(): PersistedAuthSession? {
        val session = store?.readSession()
        accessToken = session?.accessToken
        return session
    }

    fun get(): String? = accessToken

    fun hasToken(): Boolean = !accessToken.isNullOrBlank()

    fun set(token: String?) {
        val normalized = token?.trim()?.takeIf { it.isNotEmpty() }
        accessToken = normalized
        if (normalized == null) {
            store?.clear()
        }
    }

    fun saveSession(session: PersistedAuthSession) {
        accessToken = session.accessToken
        store?.writeSession(session)
    }

    fun clear() {
        accessToken = null
        store?.clear()
    }
}
