package com.students.sibgukanban.data

import com.students.sibgukanban.model.UserProfile

internal interface ProfileRepository {
    suspend fun ensureProfile(name: String? = null): UserProfile
    suspend fun getProfile(): UserProfile
    suspend fun saveWorkSchedule(days: Set<Int>, start: Int, end: Int, reminders: Boolean): UserProfile
}
