package com.students.sibgukanban.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.students.sibgukanban.model.UserProfile
import com.students.sibgukanban.ui.screens.AttachmentsPanel
import com.students.sibgukanban.ui.screens.BoardScreen
import com.students.sibgukanban.ui.screens.DeadlineCalendarScreen
import com.students.sibgukanban.ui.screens.MembersScreen
import com.students.sibgukanban.ui.screens.TaskDetailScreen
import com.students.sibgukanban.ui.screens.TaskEditorScreen

@Composable
internal fun BoardRoutes(
    state: BoardUiState,
    viewModel: BoardViewModel,
    profile: UserProfile?,
    onBack: () -> Unit,
    onRoomRemoved: (String) -> Unit,
) {
    val context = LocalContext.current
    when (state.page) {
        BoardPage.BOARD -> BoardRoute(state, viewModel, profile?.id.orEmpty(), onBack)
        BoardPage.DETAIL -> TaskDetailRoute(state, viewModel, profile)
        BoardPage.EDITOR -> TaskEditorScreen(
            creating = state.createTask,
            task = if (state.createTask) null else state.selectedTask,
            busy = state.busy,
            onBack = onBack,
            onChooseDeadline = { current, selected -> chooseDeadline(context, current, selected) },
            onSave = viewModel::saveTask,
        )
        BoardPage.MEMBERS -> MembersRoute(state, viewModel, onRoomRemoved)
        BoardPage.CALENDAR -> DeadlineCalendarScreen(
            roomName = state.room?.name.orEmpty(),
            tasksWithDeadlines = state.tasks.filter { !it.hidden && it.dueAt != null },
            onBack = { viewModel.navigate(BoardPage.BOARD) },
            onOpenTask = viewModel::openTask,
        )
    }
}

@Composable
private fun BoardRoute(
    state: BoardUiState,
    viewModel: BoardViewModel,
    currentUserId: String,
    onBack: () -> Unit,
) {
    val room = state.room ?: return
    val visibleTasks = state.visibleTasks(currentUserId)
    BoardCalendarExport(visibleTasks, viewModel::showNotice) { canExport, onExport ->
        BoardScreen(
            room = room,
            tasks = state.tasks,
            visibleTasks = visibleTasks,
            canExportCalendar = canExport,
            onExportCalendar = onExport,
            statusFilter = state.statusFilter,
            onlyMine = state.onlyMine,
            personalHideDone = state.personalHideDone,
            hiddenList = state.hiddenList,
            onBack = onBack,
            onShowMembers = viewModel::showMembers,
            onNewTask = { viewModel.openEditor() },
            onShowCalendar = { viewModel.navigate(BoardPage.CALENDAR) },
            onStatusFilter = viewModel::setStatusFilter,
            onOnlyMine = viewModel::setOnlyMine,
            onPersonalHideDone = viewModel::setPersonalHideDone,
            onToggleHidden = viewModel::toggleHiddenList,
            onResetFilters = viewModel::resetFilters,
            onOpenTask = viewModel::openTask,
        )

    }
}

@Composable
private fun TaskDetailRoute(
    state: BoardUiState,
    viewModel: BoardViewModel,
    profile: UserProfile?,
) {
    val task = state.selectedTask ?: return
    val context = LocalContext.current
    TaskDetailScreen(
        task = task,
        owner = state.room?.isOwner == true,
        mine = profile?.id == task.assigneeId,
        canClaimNow = { WorkClock.isAvailable(profile) },
        onBack = { viewModel.navigate(BoardPage.BOARD) },
        onAddToCalendar = { addTaskToCalendar(context, task, viewModel::showNotice) },
        onAction = viewModel::taskAction,
        onEdit = { viewModel.openEditor(task) },
        attachments = { AttachmentsRoute(state, viewModel, profile?.id) },
    )
}

@Composable
private fun MembersRoute(
    state: BoardUiState, viewModel: BoardViewModel, onRoomRemoved: (String) -> Unit,
) {
    val room = state.room ?: return
    val clipboard = LocalClipboardManager.current
    MembersScreen(
        room = room,
        members = state.members,
        onBack = { viewModel.navigate(BoardPage.BOARD) },
        onCopyInviteCode = {
            clipboard.setText(AnnotatedString(room.inviteCode))
            viewModel.showNotice("Код скопирован")
        },
        onRename = { viewModel.changeRoom("rename", value = it) },
        onRemoveMember = { viewModel.changeRoom("remove_member", targetUser = it) },
        onRotateCode = { viewModel.changeRoom("rotate_code") },
        onLeave = { viewModel.changeRoom("leave", onRoomRemoved = onRoomRemoved) },
        onDeleteRoom = { viewModel.changeRoom("delete_room", onRoomRemoved = onRoomRemoved) },
    )
}

@Composable
private fun AttachmentsRoute(state: BoardUiState, viewModel: BoardViewModel, currentUserId: String?) {
    val task = state.selectedTask ?: return
    val room = state.room ?: return
    var attachmentIdToSave by rememberSaveable(task.id) { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.uploadAttachment(uri)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val attachment = state.attachments.find { it.id == attachmentIdToSave }
        if (uri != null && attachment != null) viewModel.saveAttachment(attachment, uri)
        attachmentIdToSave = null
    }
    AttachmentsPanel(
        files = state.attachments,
        busy = state.busy,
        canUpload = !task.hidden,
        canDelete = { it.uploaderId == currentUserId || room.isOwner },
        onPickFile = { picker.launch(arrayOf("*/*")) },
        onOpenFile = viewModel::openAttachment,
        onSaveFile = {
            attachmentIdToSave = it.id
            save.launch(it.fileName)
        },
        onDeleteFile = viewModel::deleteAttachment,
    )
}
