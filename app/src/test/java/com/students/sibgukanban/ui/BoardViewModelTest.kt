package com.students.sibgukanban.ui

import android.net.Uri
import com.students.sibgukanban.data.AttachmentRepository
import com.students.sibgukanban.data.ProfileRepository
import com.students.sibgukanban.data.RoomRepository
import com.students.sibgukanban.data.SessionExpiredException
import com.students.sibgukanban.data.SessionRepository
import com.students.sibgukanban.data.TaskRepository
import com.students.sibgukanban.model.Attachment
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.UserProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeRepository()
    private lateinit var viewModel: BoardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = BoardViewModel(rooms = repository, tasks = repository, attachments = repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun invalidTitleDoesNotRequestWrite() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        viewModel.openEditor()

        viewModel.saveTask("  ", "", null)
        advanceUntilIdle()

        assertEquals(0, repository.successfulWrites)
        assertEquals(BoardPage.EDITOR, viewModel.uiState.value.page)
        assertEquals("Введите название задачи", viewModel.uiState.value.notice)
        assertFalse(viewModel.uiState.value.busy)
    }

    @Test
    fun rejectedWriteKeepsEditorOpenForRetry() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        viewModel.openEditor()
        repository.writeError = IOException("Сервер отклонил запись")

        viewModel.saveTask("Задача", "", null)
        advanceUntilIdle()

        assertEquals(BoardPage.EDITOR, viewModel.uiState.value.page)
        assertEquals("Сервер отклонил запись", viewModel.uiState.value.notice)
        assertEquals(0, repository.successfulWrites)
        assertFalse(viewModel.uiState.value.busy)
    }

    @Test
    fun confirmedWriteWithFailedRefreshClosesEditorAndIgnoresRepeatedSave() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        viewModel.openEditor()
        repository.readTasks = { throw IOException("Связь потеряна") }

        viewModel.saveTask("Задача", "", null)
        viewModel.saveTask("Задача", "", null)
        advanceUntilIdle()

        assertEquals(BoardPage.BOARD, viewModel.uiState.value.page)
        assertEquals("Задача создана. Не удалось обновить данные.", viewModel.uiState.value.notice)
        assertTrue(viewModel.uiState.value.offline)
        assertFalse(viewModel.uiState.value.busy)

        viewModel.saveTask("Задача", "", null)
        advanceUntilIdle()
        assertEquals(1, repository.successfulWrites)
    }

    @Test
    fun latePollDoesNotOverwriteBoardRefreshedAfterSaving() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        val staleResponse = CompletableDeferred<List<KanbanTask>>()
        repository.readTasks = { staleResponse.await() }
        val poll = launch { viewModel.refreshVisibleScreen() }
        runCurrent()

        repository.readTasks = { listOf(savedTask) }
        viewModel.openEditor()
        viewModel.saveTask(savedTask.title, "", null)
        runCurrent()
        assertEquals(listOf(savedTask), viewModel.uiState.value.tasks)

        staleResponse.complete(emptyList())
        poll.join()

        assertEquals(listOf(savedTask), viewModel.uiState.value.tasks)
        assertEquals("Задача создана", viewModel.uiState.value.notice)
    }

    @Test
    fun openingAnotherRoomClearsThePreviousSelectionAndFilters() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        viewModel.openEditor(savedTask)
        viewModel.setOnlyMine(true)
        viewModel.setStatusFilter("doing")

        viewModel.loadRoom(otherRoom.id)

        assertEquals(otherRoom, viewModel.uiState.value.room)
        assertEquals(BoardPage.BOARD, viewModel.uiState.value.page)
        assertEquals(null, viewModel.uiState.value.selectedTask)
        assertEquals("all", viewModel.uiState.value.statusFilter)
        assertFalse(viewModel.uiState.value.onlyMine)
    }

    @Test
    fun losingAccessClearsBoardAndReportsWhichRoomWasClosed() = runTest(dispatcher) {
        viewModel.loadRoom(room.id)
        repository.readTasks = { throw IOException("Нет доступа к комнате") }

        val unavailableRoom = viewModel.refreshVisibleScreen()

        assertEquals(room.id, unavailableRoom)
        assertEquals(BoardUiState(), viewModel.uiState.value)
    }

    @Test
    fun appReturnsHomeWhenBoardLosesAccess() = runTest(dispatcher) {
        val auth = FakeSession()
        val app = KanbanViewModel(
            session = auth, profiles = auth, rooms = repository, board = viewModel,
        ) {}
        app.retrySession()
        advanceUntilIdle()
        assertEquals(Page.HOME, app.uiState.value.page)
        assertEquals(listOf(room, otherRoom), app.uiState.value.rooms)

        app.selectRoom(room.id)
        advanceUntilIdle()
        assertEquals(Page.BOARD, app.uiState.value.page)
        repository.readTasks = { throw IOException("Нет доступа к комнате") }

        app.refreshVisibleScreen()

        assertEquals(Page.HOME, app.uiState.value.page)
        assertEquals(listOf(otherRoom), app.uiState.value.rooms)
        assertEquals("Доступ к комнате прекращён", app.uiState.value.notice)
        assertEquals(BoardUiState(), viewModel.uiState.value)
    }

    @Test
    fun startupRestoresRoomsWithoutCredentials() = runTest(dispatcher) {
        val auth = FakeSession()
        val restoration = CompletableDeferred<Unit>()
        auth.restore = { restoration.await() }
        val app = KanbanViewModel(auth, auth, repository, viewModel) {}

        app.start(null)
        runCurrent()
        assertTrue(app.uiState.value.restoringSession)

        restoration.complete(Unit)
        advanceUntilIdle()
        assertEquals(Page.HOME, app.uiState.value.page)
        assertFalse(app.uiState.value.restoringSession)
        assertEquals(listOf(room, otherRoom), app.uiState.value.rooms)
    }

    @Test
    fun temporaryRestorationFailureCanBeRetriedWithoutCredentials() = runTest(dispatcher) {
        val auth = FakeSession().apply { restore = { throw IOException("Нет сети") } }
        val app = KanbanViewModel(auth, auth, repository, viewModel) {}

        app.start(null)
        advanceUntilIdle()
        assertTrue(app.uiState.value.hasSession)
        assertFalse(app.uiState.value.restoringSession)
        assertEquals(Page.AUTH, app.uiState.value.page)

        auth.restore = {}
        app.retrySession()
        advanceUntilIdle()
        assertEquals(Page.HOME, app.uiState.value.page)
    }

    @Test
    fun revokedSessionReturnsToSignIn() = runTest(dispatcher) {
        val auth = FakeSession().apply { restore = { throw SessionExpiredException() } }
        val app = KanbanViewModel(auth, auth, repository, viewModel) {}

        app.start(null)
        advanceUntilIdle()

        assertFalse(auth.hasSession)
        assertFalse(app.uiState.value.hasSession)
        assertFalse(app.uiState.value.restoringSession)
        assertEquals(Page.AUTH, app.uiState.value.page)
        assertEquals("Сессия истекла. Войдите снова.", app.uiState.value.notice)
    }

    private class FakeSession : SessionRepository, ProfileRepository {
        override val configured = true
        override var hasSession = true
            private set
        var restore: suspend () -> Unit = {}

        override suspend fun restoreSession() = restore()
        override suspend fun getProfile() = UserProfile(room.ownerId, "Студент", "user@example.com")

        override fun signOut() {
            hasSession = false
        }
        override suspend fun login(email: String, password: String) = unexpected()
        override suspend fun signup(name: String, email: String, password: String) = unexpected()
        override suspend fun sendPasswordReset(email: String) = unexpected()
        override fun useResetTokens(access: String, refresh: String) = unexpected()
        override suspend fun changePassword(newPassword: String) = unexpected()
        override suspend fun ensureProfile(name: String?) = unexpected()
        override suspend fun saveWorkSchedule(days: Set<Int>, start: Int, end: Int, reminders: Boolean) = unexpected()

        private fun unexpected(): Nothing = throw AssertionError("Unexpected session call")
    }

    private class FakeRepository : RoomRepository, TaskRepository, AttachmentRepository {
        var successfulWrites = 0
            private set
        var writeError: IOException? = null
        var readTasks: suspend () -> List<KanbanTask> = { emptyList() }

        override suspend fun getRoom(id: String): Room {
            return when (id) {
                room.id -> room
                otherRoom.id -> otherRoom
                else -> error("Unexpected room: $id")
            }
        }

        override suspend fun listTasks(id: String): List<KanbanTask> {
            return if (id == otherRoom.id) emptyList() else {
                check(id == room.id)
                readTasks()
            }
        }

        override suspend fun taskAction(
            roomId: String, action: String, taskId: String?, title: String?,
            description: String?, dueAt: String?,
        ) {
            check(roomId == room.id && action == "create" && taskId == null)
            writeError?.let { throw it }
            successfulWrites++
        }

        override suspend fun listRooms() = listOf(room, otherRoom)
        override suspend fun createRoom(name: String) = unexpected()
        override suspend fun joinRoom(code: String) = unexpected()
        override suspend fun listMembers(id: String) = unexpected()
        override suspend fun roomAction(roomId: String, action: String, value: String?, memberId: String?) = unexpected()
        override suspend fun listAttachments(roomId: String, taskId: String) = unexpected()
        override suspend fun uploadAttachment(roomId: String, taskId: String, uri: Uri) = unexpected()
        override suspend fun deleteAttachment(attachment: Attachment) = unexpected()
        override suspend fun downloadToCache(attachment: Attachment) = unexpected()
        override suspend fun downloadToUri(attachment: Attachment, uri: Uri) = unexpected()

        private fun unexpected(): Nothing = throw AssertionError("Unexpected repository call")
    }

    private companion object {
        val room = Room("room-1", "Команда", "user-1", "ABCDEFGH", "owner", 0)

        val otherRoom = room.copy(id = "room-2", name = "Вторая команда")

        val savedTask = KanbanTask(
            id = "task-1", roomId = room.id, title = "Задача", description = "",
            status = "todo", creatorId = room.ownerId, creatorName = "Студент",
            assigneeId = null, assigneeName = "", hidden = false, createdAt = "",
        )
    }
}
