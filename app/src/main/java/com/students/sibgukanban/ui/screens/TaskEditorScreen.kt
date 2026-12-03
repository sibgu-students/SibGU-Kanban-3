@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.components.FormInput
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.displayDate

@Composable
internal fun TaskEditorScreen(
    creating: Boolean,
    task: KanbanTask?,
    busy: Boolean,
    onBack: () -> Unit,
    onChooseDeadline: (current: String?, selected: (String) -> Unit) -> Unit,
    onSave: (title: String, description: String, dueAt: String?) -> Unit,
){
    var title by rememberSaveable(task?.id, creating){mutableStateOf(task?.title.orEmpty())}
    var description by rememberSaveable(task?.id, creating){mutableStateOf(task?.description.orEmpty())}
    var dueAt by rememberSaveable(task?.id, creating){mutableStateOf(task?.dueAt)}
    PageLayout(if(creating)"Новая задача" else "Редактирование",
        onBack={onBack()}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Hint("Название — обязательное поле. Новая задача создаётся в статусе «К выполнению».")
            Spacer(Modifier.height(12.dp))
            FormInput(title,"Название задачи",onValue={title=it})
            Spacer(Modifier.height(12.dp))
            FormInput(description,"Описание (необязательно)",minLines=5,onValue={description=it})
            Spacer(Modifier.height(12.dp))
            Text("Дедлайн (необязательно)",fontWeight=FontWeight.SemiBold,color=Ink)
            Hint(if(dueAt==null) "Срок не установлен" else displayDate(dueAt!!))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlineButton("Выбрать дату и время",Modifier.weight(1f)) {
                    onChooseDeadline(dueAt) {dueAt=it}
                }
                if(dueAt!=null) OutlineButton("Убрать",Modifier.weight(1f)) {dueAt=null}
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Сохранить",enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                onSave(title, description, dueAt)
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton("Отмена",Modifier.fillMaxWidth()) {
                onBack()
            }
        }
    }
}

@Preview(name = "Редактирование задачи", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun TaskEditorScreenPreview() {
    ScreenPreview {
        TaskEditorScreen(
            creating = false, task = PreviewData.task, busy = false,
            onBack = {}, onChooseDeadline = { _, _ -> }, onSave = { _, _, _ -> },
        )
    }
}
