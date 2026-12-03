package com.students.sibgukanban.data

import java.io.IOException

internal class SessionExpiredException : IOException("Сессия истекла. Войдите снова.")

internal class ActiveSession(
    val tokens: SessionTokens,
    val remember: Boolean,
    val identity: Any = Any(),
)

internal class SessionState(private val storage: SessionStorage) {
    private val refreshLock = Any()

    @Volatile
    private var current = storage.read()?.let { ActiveSession(it, remember = true) }

    val hasSession: Boolean get() = current != null

    @Synchronized
    fun replace(tokens: SessionTokens, remember: Boolean = true) {
        if (remember) storage.save(tokens) else storage.clear()
        current = ActiveSession(tokens, remember)
    }

    @Synchronized
    fun clear() {
        storage.clear()
        current = null
    }

    fun requireSession(): ActiveSession = current ?: throw IOException("Нужно войти в аккаунт")

    fun restore(now: Long, renew: (String) -> SessionTokens) {
        val saved = current ?: return
        val expiresAt = saved.tokens.expiresAt
        if (saved.remember && (expiresAt == null || expiresAt <= now + 30)) {
            refresh(saved, renew)
        }
    }

    fun refresh(previous: ActiveSession, renew: (String) -> SessionTokens): ActiveSession =
        synchronized(refreshLock) {
            val active = current
            if (active == null || active.identity !== previous.identity) {
                throw IOException("Сессия изменилась во время запроса")
            }
            // A concurrent request already rotated the pair for this session.
            if (active !== previous) return@synchronized active

            val tokens = try {
                renew(active.tokens.refreshToken)
            } catch (expired: SessionExpiredException) {
                synchronized(this) {
                    if (current !== active) throw IOException("Сессия изменилась во время запроса")
                    clear()
                }
                throw expired
            }

            synchronized(this) {
                if (current !== active) throw IOException("Сессия изменилась во время запроса")
                if (active.remember) storage.save(tokens)
                ActiveSession(tokens, active.remember, active.identity).also { current = it }
            }
        }
}
