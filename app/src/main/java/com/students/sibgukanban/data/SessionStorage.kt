package com.students.sibgukanban.data

import android.content.Context

internal class SessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long? = null,
) {
    companion object {
        fun from(accessToken: String?, refreshToken: String?, expiresAt: Long? = null): SessionTokens? {
            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) return null
            return SessionTokens(accessToken, refreshToken, expiresAt)
        }
    }
}

internal interface SessionStorage {
    fun read(): SessionTokens?
    fun save(tokens: SessionTokens)
    fun clear()
}

internal class PreferenceSessionStorage(context: Context) : SessionStorage {
    private val preferences = context.applicationContext.getSharedPreferences("kanban_session", Context.MODE_PRIVATE)

    // Keep the original preference keys so existing installs can restore their session.
    override fun read(): SessionTokens? = SessionTokens.from(
        preferences.getString("access_token", null),
        preferences.getString("refresh_token", null),
        preferences.getLong("expires_at", 0).takeIf { it > 0 },
    )

    override fun save(tokens: SessionTokens) {
        preferences.edit()
            .putString("access_token", tokens.accessToken)
            .putString("refresh_token", tokens.refreshToken)
            .putLong("expires_at", tokens.expiresAt ?: 0)
            .apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
    }
}
