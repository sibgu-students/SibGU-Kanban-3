package com.students.sibgukanban.data

import com.students.sibgukanban.model.KanbanTask

internal interface TaskRepository {
    suspend fun listTasks(id: String): List<KanbanTask>
    suspend fun taskAction(
        roomId: String, action: String, taskId: String? = null, title: String? = null,
        description: String? = null, dueAt: String? = null,
    )
}
