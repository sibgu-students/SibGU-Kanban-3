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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.accent
import com.students.sibgukanban.ui.faint
import com.students.sibgukanban.ui.isOverdue
import com.students.sibgukanban.ui.readDate
import com.students.sibgukanban.ui.textColor
import com.students.sibgukanban.ui.warn
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun DeadlineCalendarScreen(
    roomName: String,
    tasksWithDeadlines: List<KanbanTask>,
    onBack: () -> Unit,
    onOpenTask: (KanbanTask) -> Unit,
) {
    val now=remember { YearMonth.now() }
    var month by remember { mutableStateOf(now) }
    var chosen by remember { mutableStateOf(LocalDate.now()) }
    val byDate=tasksWithDeadlines.groupBy {readDate(it.dueAt)?.toLocalDate()}
    val label=remember(month) {
        month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy",Locale("ru")))
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={onBack()}){Text("‹ Доска")}
            Column(Modifier.weight(1f).padding(start=8.dp)) {
                Text("Календарь дедлайнов",fontWeight=FontWeight.Bold,fontSize=21.sp,color=textColor)
                Text(roomName,fontSize=12.sp,color=faint)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick={month=month.minusMonths(1)}) {Text("‹")}
            Text(label.replaceFirstChar { it.titlecase(Locale("ru")) },fontSize=18.sp,
                fontWeight=FontWeight.SemiBold,color=textColor)
            TextButton(onClick={month=month.plusMonths(1)}) {Text("›")}
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                Box(Modifier.weight(1f).padding(2.dp),contentAlignment=Alignment.Center) {
                    Text(it,fontSize=11.sp,color=faint)
                }
            }
        }
        val begin=month.atDay(1).dayOfWeek.value-1
        val cells=(begin+month.lengthOfMonth()+6)/7*7
        repeat(cells/7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val day=week*7+weekday-begin+1
                    if(day in 1..month.lengthOfMonth()) {
                        val date=month.atDay(day)
                        val selected=date==chosen
                        val hasTasks=byDate[date].orEmpty().isNotEmpty()
                        Box(Modifier.weight(1f).padding(2.dp).height(48.dp)
                            .background(if(selected) Color(0xFFE2EAFF) else Color.White, RoundedCornerShape(10.dp))
                            .clickable {chosen=date},contentAlignment=Alignment.Center) {
                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                Text("$day",fontWeight=if(selected)FontWeight.Bold else FontWeight.Normal,
                                    fontSize=13.sp,color=textColor)
                                if(hasTasks) Text("●",fontSize=10.sp,color=accent)
                            }
                        }
                    } else Box(Modifier.weight(1f).height(48.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        Text(chosen.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale("ru"))),
            fontWeight=FontWeight.Bold,color=textColor,fontSize=18.sp)
        Spacer(Modifier.height(8.dp))
        val selectedTasks=byDate[chosen].orEmpty().sortedBy {it.dueAt}
        if(selectedTasks.isEmpty()) Text("На этот день дедлайнов нет",color=faint)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=25.dp)) {
            items(selectedTasks,key={it.id}){task ->
                Card(Modifier.fillMaxWidth().clickable {
                    onOpenTask(task)
                },colors=CardDefaults.cardColors(containerColor=Color.White)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(task.title,fontWeight=FontWeight.Bold,color=textColor)
                        Text("Срок: ${readDate(task.dueAt)?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "—"}",
                            fontSize=12.sp,color=if(isOverdue(task))warn else faint)
                        Text("Статус: ${when(task.status){"todo"->"К выполнению";"doing"->"В работе";else->"Выполнена"}}",
                            fontSize=12.sp,color=faint)
                    }
                }
            }
        }
    }
}

@Preview(name = "Календарь", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun DeadlineCalendarScreenPreview() {
    ScreenPreview {
        DeadlineCalendarScreen(
            roomName = PreviewData.room.name, tasksWithDeadlines = PreviewData.tasks,
            onBack = {}, onOpenTask = {},
        )
    }
}
