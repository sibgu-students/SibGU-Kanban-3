package com.students.sibgukanban.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.students.sibgukanban.data.ProfileRepository
import com.students.sibgukanban.data.RoomRepository
import com.students.sibgukanban.data.SessionExpiredException
import com.students.sibgukanban.data.SessionRepository
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.UserProfile
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class Page { AUTH, HOME, BOARD, PROFILE, RESET_PASSWORD, WORK_SCHEDULE }

internal data class KanbanUiState(
    val page: Page = Page.AUTH,
    val profile: UserProfile? = null,
    val rooms: List<Room> = emptyList(),
    val busy: Boolean = false,
    val notice: String = "",
    val offline: Boolean = false,
    val registerMode: Boolean = false,
    val forgotMode: Boolean = false,
    val hasSession: Boolean = false,
    val restoringSession: Boolean = false,
    val passwordChanges: Int = 0,
)

internal class KanbanViewModel(
    private val session: SessionRepository,
    private val profiles: ProfileRepository,
    private val rooms: RoomRepository,
    private val board: BoardViewModel,
    private val applyReminders: (UserProfile?) -> Unit,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(KanbanUiState(hasSession = session.hasSession))
    val uiState = mutableUiState.asStateFlow()
    private var state: KanbanUiState
        get() = mutableUiState.value
        set(value) { mutableUiState.value = value }

    private var operation: Job? = null
    private var started = false
    private var actionVersion = 0L

    private fun perform(action: suspend () -> Unit) {
        if (state.busy) return
        actionVersion++
        state = state.copy(busy = true)
        operation = viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (expired: SessionExpiredException) {
                endSession(expired.message.orEmpty())
            } catch (error: Exception) {
                showNotice(error.message ?: "Неизвестная ошибка")
            } finally {
                state = state.copy(busy = false, restoringSession = false, hasSession = session.hasSession)
            }
        }
    }

    fun start(link: Uri?) {
        if (started) return
        started = true
        if (!acceptRecoveryLink(link)) retrySession()
    }

    fun acceptRecoveryLink(link: Uri?): Boolean {
        if (link?.scheme != "sibgukanban3" || link.host != "reset-password") return false
        val params = Uri.parse("?" + link.encodedFragment.orEmpty())
        val access = params.getQueryParameter("access_token")
        val refresh = params.getQueryParameter("refresh_token")
        if (params.getQueryParameter("type") == "recovery" &&
            !access.isNullOrBlank() && !refresh.isNullOrBlank()
        ) {
            viewModelScope.launch {
                operation?.join()
                board.awaitIdle()
                perform {
                    board.clear()
                    session.useResetTokens(access, refresh)
                    applyReminders(null)
                    state = KanbanUiState(page = Page.RESET_PASSWORD, busy = true, hasSession = true)
                }
            }
        } else {
            showNotice("Ссылка восстановления недействительна или истекла")
        }
        return true
    }

    fun retrySession() = perform {
        if (!session.configured) {
            showNotice("Сначала подключите Supabase: заполните local.properties (см. инструкцию).")
        } else if (session.hasSession) {
            state = state.copy(restoringSession = true, notice = "")
            try {
                session.restoreSession()
                enterHome(profiles.getProfile())
            } catch (expired: SessionExpiredException) {
                throw expired
            } catch (error: IOException) {
                showNotice("Не удалось восстановить сохранённый вход. Повторите попытку. ${error.message.orEmpty()}".trim())
            }
        }
    }

    fun submitAuth(email: String, password: String, name: String, repeatedPassword: String) {
        val registering = state.registerMode
        val recovering = state.forgotMode
        when {
            !email.contains("@") || email.isBlank() -> showNotice("Введите корректную почту")
            recovering -> perform {
                session.sendPasswordReset(email)
                showNotice("Если почта разрешена в Supabase SMTP, письмо отправлено. Проверьте входящие.")
            }
            registering && name.isBlank() -> showNotice("Введите имя")
            password.length < 6 -> showNotice("Пароль должен содержать не менее 6 символов")
            registering && repeatedPassword != password -> showNotice("Пароли не совпадают")
            else -> perform {
                if (registering) {
                    if (session.signup(name, email, password)) {
                        enterHome(profiles.ensureProfile(name))
                    } else {
                        state = state.copy(registerMode = false)
                        showNotice("Подтвердите почту по ссылке из письма, затем войдите")
                    }
                } else {
                    session.login(email, password)
                    enterHome(profiles.ensureProfile())
                }
            }
        }
    }

    private suspend fun enterHome(profile: UserProfile) {
        val updatedRooms = rooms.listRooms()
        applyReminders(profile)
        state = state.copy(
            profile = profile, rooms = updatedRooms, page = Page.HOME, offline = false,
            registerMode = false, forgotMode = false,
        )
    }

    fun showNotice(message: String) {
        state = state.copy(notice = message)
    }

    fun showForgotPassword() {
        if (!state.busy) state = state.copy(forgotMode = true)
    }

    fun toggleAuthMode() {
        if (state.busy) return
        state = if (state.forgotMode) state.copy(forgotMode = false)
        else state.copy(registerMode = !state.registerMode)
    }

    fun navigate(page: Page) {
        if (state.busy || state.page == page) return
        actionVersion++
        state = state.copy(page = page)
    }

    fun goBack() {
        when (state.page) {
            Page.BOARD -> board.goBack(::closeBoard)
            Page.PROFILE -> navigate(Page.HOME)
            Page.WORK_SCHEDULE -> navigate(Page.PROFILE)
            Page.RESET_PASSWORD -> logout()
            Page.AUTH, Page.HOME -> Unit
        }
    }

    private fun closeBoard() {
        board.clear()
        navigate(Page.HOME)
    }

    fun selectRoom(id: String) = perform {
        board.loadRoom(id)
        state = state.copy(page = Page.BOARD, offline = false, notice = "")
    }

    fun onRoomRemoved(roomId: String) = perform {
        exitUnavailableRoom(roomId)
        refreshAfterWrite("Действие выполнено") { reloadRooms() }
    }

    private fun exitUnavailableRoom(roomId: String) {
        actionVersion++
        state = state.copy(page = Page.HOME, rooms = state.rooms.filterNot { it.id == roomId })
    }

    suspend fun refreshVisibleScreen() {
        val previous = state
        if (previous.busy) return
        if (!session.hasSession) {
            if (previous.hasSession) endSession(SessionExpiredException().message.orEmpty())
            return
        }
        if (previous.page == Page.BOARD) {
            try {
                val unavailableRoom = board.refreshVisibleScreen()
                if (unavailableRoom != null && state.page == Page.BOARD) {
                    exitUnavailableRoom(unavailableRoom)
                    showNotice("Доступ к комнате прекращён")
                }
            } catch (expired: SessionExpiredException) {
                if (!session.hasSession) endSession(expired.message.orEmpty())
            }
            return
        }
        if (previous.page != Page.HOME) return

        val version = actionVersion
        try {
            val updatedRooms = rooms.listRooms()
            if (version == actionVersion && state.page == Page.HOME) {
                state = state.copy(rooms = updatedRooms, offline = false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (expired: SessionExpiredException) {
            if (!session.hasSession) endSession(expired.message.orEmpty())
        } catch (_: Exception) {
            if (version == actionVersion && state.page == Page.HOME) {
                state = state.copy(offline = true)
            }
        }
    }

    fun createRoom(name: String) = perform {
        val room = rooms.createRoom(name)
        state = state.copy(rooms = state.rooms + room)
        refreshAfterWrite("Комната создана") { reloadRooms() }
    }

    fun joinRoom(code: String) = perform {
        val room = rooms.joinRoom(code)
        if (state.rooms.none { it.id == room.id }) state = state.copy(rooms = state.rooms + room)
        refreshAfterWrite("Вы присоединились к комнате") { reloadRooms() }
    }

    private suspend fun reloadRooms() {
        val updatedRooms = rooms.listRooms()
        state = state.copy(rooms = updatedRooms, offline = false)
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

    fun updateName(name: String) = perform {
        if (name.isBlank()) {
            showNotice("Введите имя")
            return@perform
        }
        val profile = profiles.ensureProfile(name)
        applyReminders(profile)
        state = state.copy(profile = profile, page = Page.PROFILE, notice = "Имя обновлено")
    }

    fun saveWorkSchedule(days: Set<Int>, start: Int, end: Int, reminders: Boolean) = perform {
        val profile = profiles.saveWorkSchedule(days, start, end, reminders)
        applyReminders(profile)
        state = state.copy(profile = profile, page = Page.PROFILE, notice = "Расписание сохранено")
    }

    fun changePassword(password: String, repeat: String? = null) {
        val resetting = state.page == Page.RESET_PASSWORD
        when {
            password.length < 6 -> showNotice("Новый пароль слишком короткий")
            resetting && password != repeat -> showNotice("Пароли не совпадают")
            else -> perform {
                session.changePassword(password)
                if (resetting) endSession("Пароль обновлён. Теперь войдите снова.")
                else state = state.copy(
                    passwordChanges = state.passwordChanges + 1,
                    notice = "Пароль изменён",
                )
            }
        }
    }

    fun logout() {
        if (!state.busy) endSession("Вы вышли из аккаунта")
    }

    private fun endSession(message: String) {
        actionVersion++
        applyReminders(null)
        board.clear()
        session.signOut()
        state = KanbanUiState(notice = message)
    }
}
