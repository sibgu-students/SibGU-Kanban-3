package com.students.sibgukanban.model

import org.json.JSONArray
import org.json.JSONObject

data class UserProfile(
    val id: String, val name: String, val email: String,
    val workDays: Set<Int> = setOf(1,2,3,4,5),
    val workStart: Int = 1020,
    val workEnd: Int = 1260,
    val reminders: Boolean = false
)
data class Attachment(
    val id: String, val taskId: String, val roomId: String,
    val fileName: String, val mediaType: String, val byteSize: Long,
    val storagePath: String, val uploaderId: String, val uploadedAt: String
)
fun JSONObject.asAttachment(): Attachment = Attachment(
    getString("id"), getString("task_id"), getString("room_id"),
    getString("file_name"), optString("media_type", "application/octet-stream"),
    optLong("byte_size"), getString("storage_path"), getString("uploader_id"),
    optString("created_at", "")
)
data class Room(
    val id: String,
    val name: String,
    val ownerId: String,
    val inviteCode: String,
    val role: String,
    val activeCount: Int
) {
    val isOwner: Boolean get() = role == "owner"
}
data class RoomMember(val userId: String, val name: String, val email: String, val role: String) {
    val isOwner: Boolean get() = role == "owner"
}
data class KanbanTask(
    val id: String,
    val roomId: String,
    val title: String,
    val description: String,
    val status: String,
    val creatorId: String,
    val creatorName: String,
    val assigneeId: String?,
    val assigneeName: String,
    val hidden: Boolean,
    val createdAt: String,
    val dueAt: String? = null
)

fun JSONObject.nullableString(field: String): String? =
    if (isNull(field) || !has(field)) null else getString(field)

fun JSONObject.asProfile(): UserProfile = UserProfile(
    getString("id"), optString("name", "Студент"), optString("email", ""),
    (optJSONArray("work_days") ?: JSONArray().put(1).put(2).put(3).put(4).put(5))
        .let { arr -> (0 until arr.length()).map { arr.optInt(it) }.toSet() },
    optInt("work_start",1020), optInt("work_end",1260), optBoolean("reminders",false)
)
fun JSONObject.asRoom(): Room = Room(
    getString("id"), getString("name"), getString("owner_id"),
    getString("invite_code"), getString("role"), optInt("active_count", 0)
)
fun JSONObject.asMember(): RoomMember = RoomMember(
    getString("user_id"), optString("name", "Участник"),
    optString("email", ""), getString("role")
)
fun JSONObject.asTask(): KanbanTask = KanbanTask(
    getString("id"), getString("room_id"), getString("title"),
    optString("description", ""), getString("status"),
    getString("creator_id"), optString("creator_name", "Участник"),
    nullableString("assignee_id"), optString("assignee_name", "Участник"),
    optBoolean("hidden", false), optString("created_at", ""),
    nullableString("due_at")
)
fun <T> JSONArray.mapObjects(convert: (JSONObject) -> T): List<T> =
    (0 until length()).map { convert(getJSONObject(it)) }
