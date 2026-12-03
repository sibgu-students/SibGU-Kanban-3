@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import com.students.sibgukanban.ui.TaskCommand
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.components.ConfirmAction
import com.students.sibgukanban.ui.components.DangerButton
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.SurfaceCard
import com.students.sibgukanban.ui.components.displayDate
import com.students.sibgukanban.ui.components.statusColor
import com.students.sibgukanban.ui.components.statusText
import com.students.sibgukanban.ui.isOverdue

@Composable
internal fun TaskDetailScreen(
    task: KanbanTask,
    owner: Boolean,
    mine: Boolean,
    canClaimNow: () -> Boolean,
    onBack: () -> Unit,
    onAddToCalendar: () -> Unit,
    onAction: (TaskCommand) -> Unit,
    onEdit: () -> Unit,
    attachments: @Composable () -> Unit,
){
    var confirmation by remember {mutableStateOf("")}
    PageLayout("Подробности задачи",onBack={onBack()}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Text(task.title,fontSize=23.sp,fontWeight=FontWeight.Bold,color=Ink)
                Spacer(Modifier.height(10.dp))
                Text(statusText(task.status),color=statusColor(task.status),fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Text(if(task.description.isBlank())"Описание отсутствует" else task.description,color=Ink)
                Spacer(Modifier.height(16.dp))
                Hint("Исполнитель: ${if(task.assigneeId==null) "Не назначен" else task.assigneeName}")
                Hint("Автор: ${task.creatorName}")
                Hint("Создана: ${displayDate(task.createdAt)}")
                if(task.dueAt!=null) {
                    Spacer(Modifier.height(8.dp))
                    Text("Дедлайн: ${displayDate(task.dueAt)}", color=if(isOverdue(task)) Danger else Primary)
                    OutlineButton("Добавить в календарь телефона",Modifier.fillMaxWidth()) {
                        onAddToCalendar()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            attachments()
            Spacer(Modifier.height(18.dp))
            if (task.hidden) {
                PrimaryButton("Восстановить",modifier=Modifier.fillMaxWidth()) {
                    onAction(TaskCommand.RESTORE)
                }
                if(owner) DangerButton("Удалить навсегда") {confirmation="delete"}
            } else when(task.status) {
                "todo" -> {
                    PrimaryButton("Взять в работу",modifier=Modifier.fillMaxWidth()) {
                        if(canClaimNow()) {
                            onAction(TaskCommand.CLAIM)
                        } else confirmation="claim_outside"
                    }
                    OutlineButton("Редактировать",Modifier.fillMaxWidth()) {onEdit()}
                    OutlineButton("Скрыть для всех",Modifier.fillMaxWidth()) {confirmation="hide"}
                }
                "doing" -> {
                    if(mine) {
                        PrimaryButton("Завершить задачу",modifier=Modifier.fillMaxWidth()) {
                            onAction(TaskCommand.FINISH)
                        }
                        OutlineButton("Редактировать",Modifier.fillMaxWidth()) {onEdit()}
                        OutlineButton("Освободить задачу",Modifier.fillMaxWidth()) {confirmation="release"}
                    } else {
                        Hint("Это чужая задача в работе: редактирование недоступно.")
                        if(owner) OutlineButton("Снять исполнителя",Modifier.fillMaxWidth()) {confirmation="force_release"}
                    }
                }
                "done" -> {
                    Hint("Выполненную задачу нельзя редактировать напрямую.")
                    if(mine) PrimaryButton("Вернуть в работу",modifier=Modifier.fillMaxWidth()) {
                        onAction(TaskCommand.REOPEN)
                    }
                    if(owner) OutlineButton("Вернуть к выполнению",Modifier.fillMaxWidth()){confirmation="reset"}
                    OutlineButton("Скрыть для всех",Modifier.fillMaxWidth()) {confirmation="hide"}
                }
            }
        }
    }
    if(confirmation.isNotBlank()) ConfirmAction(
        title=when(confirmation){
            "delete"->"Удалить задачу навсегда?";"hide"->"Скрыть задачу у всех?"
            "claim_outside"->"Вы сейчас вне рабочего времени"
            "reset"->"Сбросить выполненную задачу?";else->"Подтвердить действие?"
        }, description=if(confirmation=="claim_outside")
            "Ваш рабочий период по расписанию ещё не начался или уже закончился. Всё равно взять задачу?"
            else "«${task.title}». Изменение применяется для всей комнаты.",
        dangerous=confirmation=="delete",
        onDismiss={confirmation=""},onConfirm={
            val action = when (confirmation) {
                "claim_outside" -> TaskCommand.CLAIM
                "delete" -> TaskCommand.DELETE
                "hide" -> TaskCommand.HIDE
                "release" -> TaskCommand.RELEASE
                "force_release" -> TaskCommand.FORCE_RELEASE
                "reset" -> TaskCommand.RESET
                else -> return@ConfirmAction
            }
            confirmation=""
            onAction(action)
        })
}

@Preview(name = "Подробности задачи", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun TaskDetailScreenPreview() {
    ScreenPreview {
        TaskDetailScreen(
            task = PreviewData.task, owner = true, mine = false, canClaimNow = { true },
            onBack = {}, onAddToCalendar = {}, onAction = {}, onEdit = {},
            attachments = {
                AttachmentsPanel(
                    files = listOf(PreviewData.attachment), busy = false,
                    canUpload = true, canDelete = { true }, onPickFile = {},
                    onOpenFile = {}, onSaveFile = {}, onDeleteFile = {},
                )
            },
        )
    }
}
