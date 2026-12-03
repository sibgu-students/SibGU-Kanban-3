package com.students.sibgukanban.data

internal interface SessionRepository {
    val configured: Boolean
    val hasSession: Boolean
    suspend fun restoreSession()
    fun signOut()
    suspend fun login(email: String, password: String)
    suspend fun signup(name: String, email: String, password: String): Boolean
    suspend fun sendPasswordReset(email: String)
    fun useResetTokens(access: String, refresh: String)
    suspend fun changePassword(newPassword: String)
}
