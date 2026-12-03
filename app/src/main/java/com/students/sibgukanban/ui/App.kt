@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.students.sibgukanban.ui.components.AppScaffold
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
internal fun KanbanApp(viewModel: KanbanViewModel, boardViewModel: BoardViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val boardState by boardViewModel.uiState.collectAsStateWithLifecycle()
    val onBoard = state.page == Page.BOARD
    val hasBoardNotice = onBoard && boardState.notice.isNotBlank()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    BackHandler(enabled = state.page !in listOf(Page.AUTH, Page.HOME), onBack = viewModel::goBack)

    LaunchedEffect(lifecycle, state.page, boardState.page, boardState.room?.id) {
        if (state.page == Page.HOME || (onBoard && boardState.page != BoardPage.EDITOR)) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    delay(8000)
                    viewModel.refreshVisibleScreen()
                }
            }
        }
    }
    LaunchedEffect(lifecycle, context, onBoard) {
        if (onBoard) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                boardViewModel.openAttachments.collect { attachment ->
                    openDownloadedAttachment(context, attachment, boardViewModel::showNotice)
                }
            }
        }
    }
    KanbanTheme {
        AppScaffold(
            busy = state.busy || (onBoard && boardState.busy),
            offline = if (onBoard) boardState.offline else state.offline && state.page != Page.AUTH,
            notice = if (hasBoardNotice) boardState.notice else state.notice,
            onDismissNotice = {
                if (hasBoardNotice) boardViewModel.showNotice("") else viewModel.showNotice("")
            },
        ) {
            ScreenRoutes(state, viewModel, boardState, boardViewModel)
        }
    }
}
