@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.components.EmptyContent
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.TaskCard

@Composable
internal fun BoardScreen(
    room: Room,
    tasks: List<KanbanTask>,
    visibleTasks: List<KanbanTask>,
    canExportCalendar: Boolean,
    onExportCalendar: () -> Unit,
    statusFilter: String,
    onlyMine: Boolean,
    personalHideDone: Boolean,
    hiddenList: Boolean,
    onBack: () -> Unit,
    onShowMembers: () -> Unit,
    onNewTask: () -> Unit,
    onShowCalendar: () -> Unit,
    onStatusFilter: (String) -> Unit,
    onOnlyMine: (Boolean) -> Unit,
    onPersonalHideDone: (Boolean) -> Unit,
    onToggleHidden: () -> Unit,
    onResetFilters: () -> Unit,
    onOpenTask: (KanbanTask) -> Unit,
) {
    val count = { s: String -> tasks.count { !it.hidden && it.status==s } }
    PageLayout(room.name,"Комната • ${if (room.isOwner) "Владелец" else "Участник"}",
        onBack={onBack()},
        trailing={TextButton(onClick={onShowMembers()}){Text("Команда")}}) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            CountCard("К выполнению",count("todo"),Color(0xFFE8EEFA),Modifier.weight(1f))
            CountCard("В работе",count("doing"),Color(0xFFFFF0DE),Modifier.weight(1f))
            CountCard("Выполнена",count("done"),Color(0xFFDDF6EE),Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            PrimaryButton("+ Новая задача", modifier=Modifier.weight(1f)) { onNewTask() }
            OutlineButton("Календарь", modifier=Modifier.weight(1f)) { onShowCalendar() }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            listOf("all" to "Все", "todo" to "К выполнению", "doing" to "В работе", "done" to "Выполнена").forEach { (key,label) ->
                FilterChip(selected=statusFilter==key,onClick={onStatusFilter(key)},label={Text(label)})
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment=Alignment.CenterVertically) {
            Checkbox(checked=onlyMine,onCheckedChange={onOnlyMine(it)})
            Text("Только мои",fontSize=13.sp)
            Spacer(Modifier.width(10.dp))
            Checkbox(checked=personalHideDone,onCheckedChange={onPersonalHideDone(it)})
            Text("Скрыть выполненные",fontSize=13.sp)
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (hiddenList) "Скрытые задачи" else "Задачи",
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = onExportCalendar,
                    enabled = canExportCalendar,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    Text("(экспорт)")
                }
            }
            TextButton(onClick = onToggleHidden) {
                Text(if (hiddenList) "← На доску" else "Скрытые (${tasks.count { it.hidden }})")
            }
        }

        if (visibleTasks.isEmpty()) {
            EmptyContent("Нет подходящих задач", "Попробуйте убрать фильтры или добавьте новую задачу")
            TextButton(onClick={onResetFilters()}){
                Text("Сбросить фильтры")
            }
        }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=30.dp)) {
            items(visibleTasks,key={it.id}) { task ->
                TaskCard(task) {
                    onOpenTask(task)
                }
            }
        }
    }
}

@Composable
private fun CountCard(text:String,count:Int,color:Color,modifier:Modifier=Modifier){
    Column(modifier.clip(RoundedCornerShape(13.dp)).background(color).padding(10.dp)) {
        Text("$count",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Ink)
        Text(text,fontSize=11.sp,color=Ink,maxLines=2,lineHeight=14.sp)
    }
}

@Preview(name = "Доска", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun BoardScreenPreview() {
    ScreenPreview {
        BoardScreen(
            room = PreviewData.room, tasks = PreviewData.tasks, visibleTasks = PreviewData.tasks,
            canExportCalendar = true, onExportCalendar = {},
            statusFilter = "all", onlyMine = false, personalHideDone = false, hiddenList = false,
            onBack = {}, onShowMembers = {}, onNewTask = {}, onShowCalendar = {},
            onStatusFilter = {}, onOnlyMine = {}, onPersonalHideDone = {}, onToggleHidden = {},
            onResetFilters = {}, onOpenTask = {},
        )
    }
}
