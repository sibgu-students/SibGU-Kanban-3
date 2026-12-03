package com.students.sibgukanban.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.students.sibgukanban.data.AttachmentRepository
import com.students.sibgukanban.data.RoomRepository
import com.students.sibgukanban.data.SessionExpiredException
import com.students.sibgukanban.data.TaskRepository
import com.students.sibgukanban.model.Attachment
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.RoomMember
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal enum class BoardPage { BOARD, DETAIL, EDITOR, MEMBERS, CALENDAR }

internal data class BoardUiState(
    val page: BoardPage = BoardPage.BOARD,
    val room: Room? = null,
    val tasks: List<KanbanTask> = emptyList(),
    val members: List<RoomMember> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val selectedTask: KanbanTask? = null,
    val createTask: Boolean = false,
    val busy: Boolean = false,
    val notice: String = "",
    val offline: Boolean = false,
    val statusFilter: String = "all",
    val onlyMine: Boolean = false,
    val personalHideDone: Boolean = false,
    val hiddenList: Boolean = false,
) {
    fun visibleTasks(currentUserId: String): List<KanbanTask> = tasks.filter { task ->
        task.hidden == hiddenList &&
            (hiddenList || statusFilter == "all" || task.status == statusFilter) &&
            (!onlyMine || task.assigneeId == currentUserId) &&
            (!personalHideDone || task.status != "done")
    }
}

internal data class OpenAttachment(val file: File, val mediaType: String)

internal class BoardViewModel(
    private val rooms: RoomRepository,
    private val tasks: TaskRepository,
    private val attachments: AttachmentRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(BoardUiState())
    val uiState = mutableUiState.asStateFlow()
    private var state: BoardUiState
        get() = mutableUiState.value
        set(value) { mutableUiState.value = value }

    private val attachmentEvents = Channel<OpenAttachment>(Channel.BUFFERED)
    val openAttachments = attachmentEvents.receiveAsFlow()
    private var operation: Job? = null
    private var revision = 0L

    private fun perform(action: suspend () -> Unit) {
        if (state.busy || state.room == null) return
        val version = ++revision
        state = state.copy(busy = true)
        operation = viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (version == revision) showNotice(error.message ?: "Неизвестная ошибка")
            } finally {
                if (version == revision) state = state.copy(busy = false)
            }
        }
    }

    suspend fun awaitIdle() {
        operation?.join()
    }

    fun clear() {
        revision++
        operation?.cancel()
        operation = null
        state = BoardUiState()
        while (attachmentEvents.tryReceive().isSuccess) Unit
    }

    suspend fun loadRoom(id: String) {
        val room = rooms.getRoom(id)
        val roomTasks = tasks.listTasks(id)
        clear()
        state = BoardUiState(room = room, tasks = roomTasks)
    }

    fun navigate(page: BoardPage) {
        if (state.busy || state.page == page) return
        revision++
        state = state.copy(page = page)
    }

    fun goBack(onExit: () -> Unit) {
        if (state.busy) return
        when (state.page) {
            BoardPage.BOARD -> onExit()
            BoardPage.CALENDAR, BoardPage.DETAIL, BoardPage.MEMBERS -> navigate(BoardPage.BOARD)
            BoardPage.EDITOR -> navigate(if (state.createTask) BoardPage.BOARD else BoardPage.DETAIL)
        }
    }

    fun showNotice(message: String) {
        state = state.copy(notice = message)
    }

    fun setStatusFilter(status: String) {
        state = state.copy(statusFilter = status)
    }

    fun setOnlyMine(enabled: Boolean) {
        state = state.copy(onlyMine = enabled)
    }

    fun setPersonalHideDone(enabled: Boolean) {
        state = state.copy(personalHideDone = enabled)
    }

    fun toggleHiddenList() {
        state = state.copy(hiddenList = !state.hiddenList)
    }

    fun resetFilters() {
        state = state.copy(statusFilter = "all", onlyMine = false, personalHideDone = false)
    }

    fun showMembers() = perform {
        val roomId = state.room?.id ?: return@perform
        val members = rooms.listMembers(roomId)
        val room = rooms.getRoom(roomId)
        state = state.copy(room = room, members = members, page = BoardPage.MEMBERS, offline = false)
    }

    /** Returns the room ID if it is no longer accessible. */
    suspend fun refreshVisibleScreen(): String? {
        val previous = state
        val roomId = previous.room?.id ?: return null
        if (previous.busy || previous.page == BoardPage.EDITOR) return null
        val version = revision
        return try {
            val refreshed = readBoard(previous)
            if (version == revision) applyRefresh(refreshed)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (expired: SessionExpiredException) {
            if (version != revision) return null
            throw expired
        } catch (error: Exception) {
            if (version != revision) return null
            val message = error.message.orEmpty()
            if (message.contains("доступ", true) || message.contains("отозван", true)) {
                clear()
                roomId
            } else {
                state = state.copy(offline = true)
                null
            }
        }
    }

    private suspend fun readBoard(previous: BoardUiState): BoardUiState {
        val roomId = previous.room?.id ?: return previous
        val room = rooms.getRoom(roomId)
        val roomTasks = tasks.listTasks(roomId)
        val selected = roomTasks.find { it.id == previous.selectedTask?.id }
        val files = if (previous.page == BoardPage.DETAIL && selected != null) {
            attachments.listAttachments(roomId, selected.id)
        } else emptyList()
        val members = if (previous.page == BoardPage.MEMBERS) rooms.listMembers(roomId) else previous.members
        val taskRemoved = previous.page == BoardPage.DETAIL && selected == null
        return previous.copy(
            room = room, tasks = roomTasks, selectedTask = selected, attachments = files,
            members = members, offline = false, page = if (taskRemoved) BoardPage.BOARD else previous.page,
            notice = if (taskRemoved) "Задача больше недоступна" else previous.notice,
        )
    }

    private fun applyRefresh(refreshed: BoardUiState) {
        state = state.copy(
            room = refreshed.room, tasks = refreshed.tasks, selectedTask = refreshed.selectedTask,
            attachments = refreshed.attachments, members = refreshed.members,
            offline = refreshed.offline, page = refreshed.page,
            notice = if (state.page != refreshed.page) refreshed.notice else state.notice,
        )
    }

    fun openTask(task: KanbanTask) = perform {
        val files = attachments.listAttachments(task.roomId, task.id)
        state = state.copy(selectedTask = task, attachments = files, page = BoardPage.DETAIL)
    }

    fun openEditor(task: KanbanTask? = null) {
        if (state.busy || state.room == null) return
        revision++
        state = state.copy(createTask = task == null, selectedTask = task, page = BoardPage.EDITOR)
    }

    fun saveTask(title: String, description: String, dueAt: String?) {
        if (state.page != BoardPage.EDITOR || state.busy) return
        val error = when {
            title.isBlank() -> "Введите название задачи"
            title.length > 160 -> "Название слишком длинное"
            description.length > 4000 -> "Описание не может быть больше 4000 символов"
            else -> null
        }
        if (error != null) {
            showNotice(error)
            return
        }

        perform {
            val roomId = state.room?.id ?: return@perform
            val creating = state.createTask
            val taskId = if (creating) null else state.selectedTask?.id ?: return@perform
            tasks.taskAction(roomId, if (creating) "create" else "edit", taskId, title, description, dueAt)
            state = state.copy(page = BoardPage.BOARD)
            refreshAfterWrite(if (creating) "Задача создана" else "Задача изменена") {
                applyRefresh(readBoard(state))
            }
        }
    }

    fun taskAction(action: TaskCommand) = perform {
        val roomId = state.room?.id ?: return@perform
        val taskId = state.selectedTask?.id ?: return@perform
        tasks.taskAction(roomId, action.rpcValue, taskId)
        state = state.copy(page = BoardPage.BOARD)
        val message = when (action) {
            TaskCommand.DELETE -> "Задача окончательно удалена"
            TaskCommand.HIDE -> "Задача скрыта для всей комнаты"
            TaskCommand.RESTORE -> "Задача восстановлена"
            else -> "Изменение сохранено"
        }
        refreshAfterWrite(message) { applyRefresh(readBoard(state)) }
    }

    fun changeRoom(
        action: String,
        value: String? = null,
        targetUser: String? = null,
        onRoomRemoved: (String) -> Unit = {},
    ) = perform {
        val roomId = state.room?.id ?: return@perform
        rooms.roomAction(roomId, action, value, targetUser)
        if (action == "leave" || action == "delete_room") {
            state = BoardUiState()
            onRoomRemoved(roomId)
        } else {
            refreshAfterWrite("Действие выполнено") { applyRefresh(readBoard(state)) }
        }
    }

    private suspend fun refreshAfterWrite(message: String, refresh: suspend () -> Unit) {
        try {
            refresh()
            showNotice(message)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            state = state.copy(offline = true, notice = "$message. Не удалось обновить данные.")
        }
    }

    fun uploadAttachment(uri: Uri) = perform {
        val task = state.selectedTask ?: return@perform
        attachments.uploadAttachment(task.roomId, task.id, uri)
        refreshAfterWrite("Вложение загружено") { refreshAttachments(task) }
    }

    fun deleteAttachment(file: Attachment) = perform {
        val task = state.selectedTask ?: return@perform
        attachments.deleteAttachment(file)
        state = state.copy(attachments = state.attachments.filterNot { it.id == file.id })
        refreshAfterWrite("Вложение удалено") { refreshAttachments(task) }
    }

    private suspend fun refreshAttachments(task: KanbanTask) {
        val files = attachments.listAttachments(task.roomId, task.id)
        state = state.copy(attachments = files, offline = false)
    }

    fun saveAttachment(file: Attachment, uri: Uri) = perform {
        attachments.downloadToUri(file, uri)
        showNotice("Файл сохранён на устройство")
    }

    fun openAttachment(file: Attachment) = perform {
        attachmentEvents.send(OpenAttachment(attachments.downloadToCache(file), file.mediaType))
    }
}
