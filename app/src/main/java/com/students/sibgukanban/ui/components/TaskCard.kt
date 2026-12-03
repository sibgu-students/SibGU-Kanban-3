@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Mint
import com.students.sibgukanban.ui.Muted
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.isOverdue
import java.time.*
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun statusText(status:String):String= when(status){
    "todo"->"К выполнению";"doing"->"В работе";"done"->"Выполнена";else->status
}
internal fun statusColor(status:String):Color=when(status){
    "todo"->Primary;"doing"->Color(0xFFAE743B);else->Mint
}
internal fun displayDate(iso:String):String=try {
    OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
} catch (_:Exception){iso.take(16).replace("T"," ")}

@Composable
internal fun TaskCard(task: KanbanTask,onClick:()->Unit){
    SurfaceCard(Modifier.fillMaxWidth().clickable(onClick=onClick)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("●",color=statusColor(task.status),fontSize=15.sp)
            Spacer(Modifier.width(6.dp))
            Text(statusText(task.status),color=statusColor(task.status),fontSize=12.sp,
                fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if(task.hidden) Text("Скрыта",color=Danger,fontSize=12.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(task.title,fontSize=17.sp,fontWeight=FontWeight.Bold,color=Ink,maxLines=2)
        if(task.description.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(task.description,color=Muted,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        Hint("Исполнитель: ${if(task.assigneeId==null) "Не назначен" else task.assigneeName}")
        if(task.dueAt!=null) {
            Spacer(Modifier.height(5.dp))
            Text("Срок: ${displayDate(task.dueAt)}",fontSize=12.sp,
                color=if (isOverdue(task)) Danger else Primary)
        }
    }
}
