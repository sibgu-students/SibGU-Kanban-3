package com.students.sibgukanban.ui

import android.net.Uri
import com.students.sibgukanban.reminders.ReminderScheduler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.students.sibgukanban.data.SupabaseApi
import com.students.sibgukanban.model.*

/** Состояние приложения и сценарии навигации. Все сетевые операции — suspend. */
enum class Page { AUTH, HOME, BOARD, DETAIL, EDITOR, MEMBERS, PROFILE, RESET_PASSWORD, CALENDAR, WORK_SCHEDULE }

class AppState(val api: SupabaseApi) {
    var page by mutableStateOf(Page.AUTH)
    var profile by mutableStateOf<UserProfile?>(null)
    var rooms by mutableStateOf<List<Room>>(emptyList())
    var room by mutableStateOf<Room?>(null)
    var tasks by mutableStateOf<List<KanbanTask>>(emptyList())
    var members by mutableStateOf<List<RoomMember>>(emptyList())
    var attachments by mutableStateOf<List<Attachment>>(emptyList())
    var selectedTask by mutableStateOf<KanbanTask?>(null)
    var createTask by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var notice by mutableStateOf("")
    var offline by mutableStateOf(false)
    var statusFilter by mutableStateOf("all")
    var onlyMine by mutableStateOf(false)
    var personalHideDone by mutableStateOf(false)
    var hiddenList by mutableStateOf(false)
    var registerMode by mutableStateOf(false)
    var forgotMode by mutableStateOf(false)

    suspend fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        try { action() }
        catch (error: Exception) { notice = error.message ?: "Неизвестная ошибка" }
        finally { busy = false }
    }

    suspend fun initialize() = perform {
        if (!api.configured) {
            notice = "Сначала подключите Supabase: заполните local.properties (см. инструкцию)."
            return@perform
        }
        if (api.hasSession) {
            try {
                profile = api.getProfile()
                profile?.let { ReminderScheduler.applyProfile(api.context,it) }
                reloadRooms()
                page = Page.HOME
            } catch (error: Exception) {
                // Сетевой сбой — не повод уничтожать сохранённую сессию.
                // При возвращении интернета можно нажать «Повторить сохранённый вход».
                page = Page.AUTH
                notice = "Не удалось загрузить данные: ${error.message}. Проверьте интернет и повторите вход."
            }
        }
    }

    suspend fun afterLogin(name: String? = null) {
        profile = api.ensureProfile(name)
        profile?.let { ReminderScheduler.applyProfile(api.context,it) }
        reloadRooms()
        page = Page.HOME
        registerMode = false
        forgotMode = false
    }

    suspend fun reloadRooms() {
        rooms = api.listRooms()
        offline = false
    }

    suspend fun selectRoom(id: String) {
        room = api.getRoom(id)
        tasks = api.listTasks(id)
        selectedTask = null
        attachments=emptyList()
        statusFilter = "all"
        onlyMine = false
        hiddenList = false
        personalHideDone = false
        page = Page.BOARD
    }

    suspend fun refreshRoom() {
        val id = room?.id ?: return
        val r = api.getRoom(id)
        val list = api.listTasks(id)
        room = r
        tasks = list
        offline = false
        val old = selectedTask
        if (old != null) {
            selectedTask = list.find { it.id == old.id }
            if(page==Page.DETAIL && selectedTask!=null) attachments=api.listAttachments(id,old.id)
            if (selectedTask == null && page == Page.DETAIL) {
                page = Page.BOARD
                notice = "Задача больше недоступна"
            }
        }
    }

    suspend fun refreshMembers() {
        members = api.listMembers(room?.id ?: return)
        room = api.getRoom(room!!.id)
    }

    suspend fun quietRefresh() {
        if (busy || !api.hasSession) return
        try {
            when (page) {
                Page.HOME -> reloadRooms()
                Page.BOARD, Page.DETAIL, Page.MEMBERS, Page.CALENDAR -> {
                    refreshRoom()
                    if (page == Page.MEMBERS) refreshMembers()
                }
                else -> Unit
            }
        } catch (e: Exception) {
            offline = true
            // Не выводим "успех" и не затираем данные на сетевых сбоях.
            // После исключения из комнаты пользователь возвращается к списку.
            if ((e.message ?: "").contains("доступ", true) ||
                (e.message ?: "").contains("отозван", true)) {
                room = null
                page = Page.HOME
                notice = "Доступ к комнате прекращён"
                runCatching { reloadRooms() }
            }
        }
    }

    suspend fun createRoom(name: String) {
        api.createRoom(name)
        reloadRooms()
        notice = "Комната создана"
    }
    suspend fun joinRoom(code: String) {
        api.joinRoom(code)
        reloadRooms()
        notice = "Вы присоединились к комнате"
    }
    suspend fun openTask(task: KanbanTask) {
        selectedTask=task
        attachments=api.listAttachments(task.roomId,task.id)
        page=Page.DETAIL
    }
    suspend fun refreshAttachments() {
        val task=selectedTask?:return
        attachments=api.listAttachments(task.roomId,task.id)
    }
    suspend fun uploadAttachment(uri: Uri) {
        val task=selectedTask ?: return
        api.uploadAttachment(task.roomId,task.id,uri)
        refreshAttachments()
        notice="Вложение загружено"
    }
    suspend fun deleteAttachment(file: Attachment) {
        api.deleteAttachment(file)
        refreshAttachments()
        notice="Вложение удалено"
    }
    fun openEditor(task: KanbanTask? = null) {
        createTask = task == null
        selectedTask = task
        page = Page.EDITOR
    }
    suspend fun saveTask(title: String, description: String, dueAt: String?) {
        val id = room?.id ?: return
        val action = if (createTask) "create" else "edit"
        api.taskAction(id, action, if (createTask) null else selectedTask?.id, title, description, dueAt)
        refreshRoom()
        page = Page.BOARD
        notice = if (createTask) "Задача создана" else "Задача изменена"
    }
    suspend fun taskAction(action: String) {
        val roomId = room?.id ?: return
        val taskId = selectedTask?.id ?: return
        api.taskAction(roomId, action, taskId)
        refreshRoom()
        page = Page.BOARD
        notice = when (action) {
            "delete" -> "Задача окончательно удалена"
            "hide" -> "Задача скрыта для всей комнаты"
            "restore" -> "Задача восстановлена"
            else -> "Изменение сохранено"
        }
    }
    suspend fun changeRoom(action: String, value: String? = null, targetUser: String? = null) {
        val id = room?.id ?: return
        api.roomAction(id,action,value,targetUser)
        if (action == "leave" || action == "delete_room") {
            room = null; page = Page.HOME; reloadRooms()
        } else {
            refreshRoom()
            refreshMembers()
        }
        notice = "Действие выполнено"
    }
    suspend fun updateName(name: String) {
        profile = api.ensureProfile(name)
        profile?.let { ReminderScheduler.applyProfile(api.context,it) }
        page = Page.PROFILE
        notice = "Имя обновлено"
    }
    suspend fun saveWorkSchedule(days:Set<Int>,start:Int,end:Int,reminders:Boolean) {
        profile=api.saveWorkSchedule(days,start,end,reminders)
        profile?.let { ReminderScheduler.applyProfile(api.context,it) }
        page=Page.PROFILE
        notice="Расписание сохранено"
    }
    fun logout() {
        ReminderScheduler.clear(api.context)
        api.signOut()
        offline = false
        profile = null; rooms = emptyList(); room = null
        tasks = emptyList(); members = emptyList(); attachments=emptyList(); selectedTask = null
        page = Page.AUTH
        notice = "Вы вышли из аккаунта"
    }
}
