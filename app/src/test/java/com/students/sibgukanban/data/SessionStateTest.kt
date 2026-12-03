package com.students.sibgukanban.data

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateTest {
    private val storage = MemorySessionStorage()

    @Test
    fun newClientRestoresTheSavedSessionAndLogoutRemovesIt() {
        SessionState(storage).replace(SessionTokens("access", "refresh", 200))
        val reopened = SessionState(storage)

        reopened.restore(100) { error("A fresh access token should not be refreshed") }
        assertEquals("access", reopened.requireSession().tokens.accessToken)

        reopened.clear()
        assertFalse(SessionState(storage).hasSession)
    }

    @Test
    fun legacySessionRefreshesOnlyOnceAndSavesTheRotatedTokens() {
        storage.save(SessionTokens("old-access", "old-refresh"))
        val reopened = SessionState(storage)
        val old = reopened.requireSession()
        reopened.restore(100) { refreshToken ->
            assertEquals("old-refresh", refreshToken)
            SessionTokens("new-access", "new-refresh", 300)
        }

        val refreshed = reopened.refresh(old) { error("The same session has already been refreshed") }
        assertEquals("new-access", refreshed.tokens.accessToken)
        assertEquals("new-refresh", SessionState(storage).requireSession().tokens.refreshToken)
    }

    @Test
    fun networkFailureLeavesSavedTokensAvailableForRetry() {
        storage.save(SessionTokens("access", "refresh", 60))
        val state = SessionState(storage)
        assertThrows(IOException::class.java) {
            state.restore(100) { throw IOException("Offline") }
        }

        assertTrue(state.hasSession)
        assertEquals("refresh", SessionState(storage).requireSession().tokens.refreshToken)
        state.restore(100) { SessionTokens("recovered", "new-refresh", 300) }
        assertEquals("recovered", state.requireSession().tokens.accessToken)
    }

    @Test
    fun explicitlyRevokedSessionIsNotRestoredOnTheNextLaunch() {
        storage.save(SessionTokens("expired", "revoked", 60))
        val state = SessionState(storage)
        assertThrows(SessionExpiredException::class.java) {
            state.restore(100) { throw SessionExpiredException() }
        }

        assertFalse(state.hasSession)
        assertNull(storage.read())
        assertFalse(SessionState(storage).hasSession)
    }

    @Test
    fun lateRefreshCannotRestoreTokensAfterLogout() {
        val state = SessionState(storage)
        state.replace(SessionTokens("access", "refresh"))
        val previous = state.requireSession()

        assertThrows(IOException::class.java) {
            state.refresh(previous) {
                state.clear()
                SessionTokens("stale-access", "stale-refresh")
            }
        }

        assertFalse(state.hasSession)
        assertNull(storage.read())
    }

    @Test
    fun recoverySessionStaysInMemoryEvenWhenItsTokensRotate() {
        val state = SessionState(storage)
        state.replace(SessionTokens("access", "refresh"))
        state.replace(SessionTokens("recovery", "recovery-refresh"), remember = false)
        state.refresh(state.requireSession()) { SessionTokens("rotated", "rotated-refresh") }

        assertEquals("rotated", state.requireSession().tokens.accessToken)
        assertFalse(SessionState(storage).hasSession)
    }
}

private class MemorySessionStorage : SessionStorage {
    private var tokens: SessionTokens? = null

    override fun read(): SessionTokens? = tokens

    override fun save(tokens: SessionTokens) {
        this.tokens = tokens
    }

    override fun clear() {
        tokens = null
    }
}
