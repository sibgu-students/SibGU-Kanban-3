@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.students.sibgukanban.model.Attachment
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.RoomMember
import com.students.sibgukanban.model.UserProfile
import com.students.sibgukanban.ui.Background
import com.students.sibgukanban.ui.KanbanTheme
import java.time.*

@Composable
internal fun ScreenPreview(content: @Composable () -> Unit) {
    KanbanTheme { Surface(color = Background, content = content) }
}

internal object PreviewData {
    val profile = UserProfile("user-1", "Анна", "anna@example.com")
    val room = Room("room-1", "Учебный проект", profile.id, "ABCDEFGH", "owner", 2)
    val members = listOf(
        RoomMember(profile.id, profile.name, profile.email, "owner"),
        RoomMember("user-2", "Михаил", "mikhail@example.com", "member"),
    )
    private val today = ZonedDateTime.now().withHour(18).withMinute(0).toOffsetDateTime().toString()
    val task = KanbanTask(
        id = "task-1", roomId = room.id, title = "Подготовить макет доски",
        description = "Собрать карточки и состояния для первого показа.",
        status = "todo", creatorId = profile.id, creatorName = profile.name,
        assigneeId = null, assigneeName = "", hidden = false, createdAt = today, dueAt = today,
    )
    val tasks = listOf(task, task.copy(
        id = "task-2", title = "Проверить экран входа", description = "",
        status = "doing", assigneeId = "user-2", assigneeName = "Михаил",
    ))
    val attachment = Attachment(
        id = "attachment-1", taskId = task.id, roomId = room.id, fileName = "Макет.pdf",
        mediaType = "application/pdf", byteSize = 24576,
        storagePath = "preview/maket.pdf", uploaderId = profile.id, uploadedAt = today,
    )
}
