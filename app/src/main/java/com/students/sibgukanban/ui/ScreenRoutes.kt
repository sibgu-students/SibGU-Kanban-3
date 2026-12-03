@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.students.sibgukanban.ui.screens.AuthScreen
import com.students.sibgukanban.ui.screens.HomeScreen
import com.students.sibgukanban.ui.screens.ProfileScreen
import com.students.sibgukanban.ui.screens.ResetPasswordScreen
import com.students.sibgukanban.ui.screens.WorkScheduleScreen

@Composable
internal fun ScreenRoutes(
    state: KanbanUiState,
    viewModel: KanbanViewModel,
    boardState: BoardUiState,
    boardViewModel: BoardViewModel,
) {
    when (state.page) {
        Page.AUTH -> AuthScreen(
            register = state.registerMode,
            forgot = state.forgotMode,
            busy = state.busy,
            hasSession = state.hasSession,
            restoringSession = state.restoringSession,
            onSubmit = viewModel::submitAuth,
            onRetrySession = viewModel::retrySession,
            onForgotPassword = viewModel::showForgotPassword,
            onToggleMode = viewModel::toggleAuthMode,
        )
        Page.HOME -> HomeScreen(
            profileName = state.profile?.name,
            rooms = state.rooms,
            onShowProfile = { viewModel.navigate(Page.PROFILE) },
            onSelectRoom = viewModel::selectRoom,
            onCreateRoom = viewModel::createRoom,
            onJoinRoom = viewModel::joinRoom,
        )
        Page.BOARD -> BoardRoutes(
            state = boardState,
            viewModel = boardViewModel,
            profile = state.profile,
            onBack = viewModel::goBack,
            onRoomRemoved = viewModel::onRoomRemoved,
        )
        Page.PROFILE -> {
            val profile = state.profile ?: return
            ProfileScreen(
                profile = profile,
                passwordChanges = state.passwordChanges,
                onBack = { viewModel.navigate(Page.HOME) },
                onUpdateName = viewModel::updateName,
                onShowSchedule = { viewModel.navigate(Page.WORK_SCHEDULE) },
                onChangePassword = { viewModel.changePassword(it) },
                onLogout = viewModel::logout,
            )
        }
        Page.RESET_PASSWORD -> ResetPasswordScreen(onChangePassword = viewModel::changePassword)
        Page.WORK_SCHEDULE -> WorkScheduleRoute(state, viewModel)
    }
}

@Composable
private fun WorkScheduleRoute(state: KanbanUiState, viewModel: KanbanViewModel) {
    val profile = state.profile ?: return
    val context = LocalContext.current
    var reminders by rememberSaveable(profile.id) { mutableStateOf(profile.reminders) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminders = granted
        if (!granted) viewModel.showNotice("Разрешение на уведомления не выдано: напоминания отключены")
    }
    WorkScheduleScreen(
        profile = profile,
        startLabel = WorkClock.label(profile.workStart),
        endLabel = WorkClock.label(profile.workEnd),
        reminders = reminders,
        busy = state.busy,
        onBack = { viewModel.navigate(Page.PROFILE) },
        onReminderToggle = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
            ) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else reminders = enabled
        },
        onSave = { days, start, end ->
            val startMinutes = WorkClock.parse(start)
            val endMinutes = WorkClock.parse(end)
            if (startMinutes == null || endMinutes == null || startMinutes >= endMinutes) {
                viewModel.showNotice("Проверьте время в формате ЧЧ:ММ, начало раньше окончания")
            } else viewModel.saveWorkSchedule(days, startMinutes, endMinutes, reminders)
        },
    )
}
