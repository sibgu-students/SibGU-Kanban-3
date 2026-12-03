@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.students.sibgukanban.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.students.sibgukanban.model.Attachment
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.UserProfile
import kotlinx.coroutines.launch
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val accent=Color(0xFF4F70ED)
private val textColor=Color(0xFF17243D)
private val faint=Color(0xFF65748B)
private val warn=Color(0xFFB84D3C)

private fun readDate(raw:String?): ZonedDateTime? = try {
    if(raw==null) null else OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault())
} catch (_:Exception) { null }
fun isOverdue(task:KanbanTask):Boolean = task.status!="done" &&
    (readDate(task.dueAt)?.toInstant()?.isBefore(Instant.now()) == true)

/** Simple Android platform picker avoids extra library and time zone conversion ambiguity. */
fun chooseDeadline(context:Context,current:String?,selected:(String)->Unit) {
    val old=readDate(current) ?: ZonedDateTime.now().plusDays(1).withHour(18).withMinute(0)
    DatePickerDialog(context,{ _,year,month,day ->
        TimePickerDialog(context,{_,h,m ->
            val value=LocalDateTime.of(year,month+1,day,h,m)
                .atZone(ZoneId.systemDefault()).toOffsetDateTime().toString()
            selected(value)
        },old.hour,old.minute,true).show()
    },old.year,old.monthValue-1,old.dayOfMonth).show()
}

fun addTaskToCalendar(context:Context,task:KanbanTask,notify:(String)->Unit) {
    val instant=readDate(task.dueAt)?.toInstant() ?: run {
        notify("Сначала установите дедлайн задачи")
        return
    }
    val begin=instant.toEpochMilli()
    val intent=Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE,task.title)
        .putExtra(CalendarContract.Events.DESCRIPTION,task.description)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,begin + 30L*60L*1000L)
    try {
        context.startActivity(intent)
    } catch (_:Exception) { notify("Не найдено приложение календаря. Установите календарь на телефон") }
}

object WorkClock {
    fun isAvailable(profile: UserProfile?):Boolean {
        if(profile==null) return true
        val now=ZonedDateTime.now()
        val minute=now.hour*60+now.minute
        return now.dayOfWeek.value in profile.workDays &&
            minute>=profile.workStart && minute<profile.workEnd
    }
    fun label(minutes:Int)="%02d:%02d".format(Locale.ROOT,minutes/60,minutes%60)
    fun parse(text:String):Int? {
        val parts=text.trim().split(":")
        if(parts.size!=2 || parts.any{it.length!=2 || it.toIntOrNull()==null}) return null
        val h=parts[0].toInt();val m=parts[1].toInt()
        if(h !in 0..23 || m !in 0..59) return null
        return h*60+m
    }
}

@Composable
fun DeadlineCalendarScreen(state:AppState) {
    val scope=rememberCoroutineScope()
    val now=remember { YearMonth.now() }
    var month by remember { mutableStateOf(now) }
    var chosen by remember { mutableStateOf(LocalDate.now()) }
    val tasks=state.tasks.filter{!it.hidden && it.dueAt!=null}
    val byDate=tasks.groupBy {readDate(it.dueAt)?.toLocalDate()}
    val label=remember(month) {
        month.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy",Locale("ru")))
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={state.page=Page.BOARD}){Text("‹ Доска")}
            Column(Modifier.weight(1f).padding(start=8.dp)) {
                Text("Календарь дедлайнов",fontWeight=FontWeight.Bold,fontSize=21.sp,color=textColor)
                Text(state.room?.name.orEmpty(),fontSize=12.sp,color=faint)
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
                    scope.launch {state.perform{state.openTask(task)}}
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

@Composable
fun WorkScheduleScreen(state:AppState) {
    val profile=state.profile ?: return
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var days by remember(profile.id) { mutableStateOf(profile.workDays) }
    var start by remember(profile.id) {mutableStateOf(WorkClock.label(profile.workStart))}
    var end by remember(profile.id) {mutableStateOf(WorkClock.label(profile.workEnd))}
    var reminders by remember(profile.id) { mutableStateOf(profile.reminders) }
    var permissionPrompt by remember {mutableStateOf(false)}
    val askPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {granted ->
        if(granted) reminders=true else {
            reminders=false
            state.notice="Разрешение на уведомления не выдано: напоминания отключены"
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        TextButton(onClick={state.page=Page.PROFILE}){Text("‹ Профиль")}
        Text("Моё рабочее время",fontSize=23.sp,fontWeight=FontWeight.Bold,color=textColor)
        Spacer(Modifier.height(6.dp))
        Text("Это личное расписание. Оно не запрещает работать вне выбранных часов.",color=faint)
        Spacer(Modifier.height(20.dp))
        Text("Рабочие дни",fontWeight=FontWeight.SemiBold,color=textColor)
        Spacer(Modifier.height(8.dp))
        val labels=listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                (row*4+1..minOf(row*4+4,7)).forEach { day ->
                    FilterChip(selected=day in days,onClick={
                        days=if(day in days) days-day else days+day
                    },label={Text(labels[day-1])})
                }
            }
        }
        Spacer(Modifier.height(15.dp))
        OutlinedTextField(value=start,onValueChange={start=it},label={Text("Начало (ЧЧ:ММ)")},
            modifier=Modifier.fillMaxWidth(),singleLine=true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value=end,onValueChange={end=it},label={Text("Окончание (ЧЧ:ММ)")},
            modifier=Modifier.fillMaxWidth(),singleLine=true)
        Spacer(Modifier.height(8.dp))
        Text("Например: 17:00–21:00. Ночное расписание через полночь в этой версии не поддерживается.",
            fontSize=12.sp,color=faint)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            Switch(checked=reminders,onCheckedChange={value ->
                if(value && Build.VERSION.SDK_INT>=33 &&
                    ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)
                        !=PackageManager.PERMISSION_GRANTED) {
                    askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else reminders=value
            })
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Локальные напоминания",fontWeight=FontWeight.Medium,color=textColor)
                Text("О начале и завершении рабочего периода",fontSize=12.sp,color=faint)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Android может немного задерживать напоминания из-за энергосбережения. Интернет для них не нужен.",
            fontSize=12.sp,color=faint)
        Spacer(Modifier.height(20.dp))
        Button(onClick={
            val a=WorkClock.parse(start);val b=WorkClock.parse(end)
            if(a==null || b==null || a>=b) state.notice="Проверьте время в формате ЧЧ:ММ, начало раньше окончания"
            else scope.launch {state.perform {state.saveWorkSchedule(days,a,b,reminders)}}
        },enabled=!state.busy,modifier=Modifier.fillMaxWidth()) {Text("Сохранить расписание")}
    }
}

@Composable
fun AttachmentsPanel(state:AppState) {
    val task=state.selectedTask ?: return
    val room=state.room ?: return
    val me=state.profile?.id
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    var toSave by remember{mutableStateOf<Attachment?>(null)}
    var toDelete by remember {mutableStateOf<Attachment?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
        if(uri!=null) scope.launch {state.perform{state.uploadAttachment(uri)}}
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")){uri ->
        val chosen=toSave
        if(uri!=null && chosen!=null) scope.launch { state.perform {
            state.api.downloadToUri(chosen,uri)
            state.notice="Файл сохранён на устройство"
        } }
        toSave=null
    }
    Card(colors=CardDefaults.cardColors(containerColor=Color.White),
        modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Вложения · ${state.attachments.size}",fontSize=17.sp,
                    fontWeight=FontWeight.Bold,color=textColor,modifier=Modifier.weight(1f))
                if(!task.hidden) TextButton(enabled=!state.busy,onClick={picker.launch(arrayOf("*/*"))}) {
                    Text("+ Добавить")
                }
            }
            if(state.attachments.isEmpty()) Text("Пока нет прикреплённых файлов",color=faint,fontSize=13.sp)
            state.attachments.forEach {file ->
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Text(file.fileName,color=textColor,fontWeight=FontWeight.SemiBold,
                    maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("${file.byteSize/1024} КБ • ${file.mediaType}",fontSize=11.sp,color=faint)
                Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                    TextButton(enabled=!state.busy,onClick={
                        scope.launch {state.perform{
                            val local=state.api.downloadToCache(file)
                            val uri=FileProvider.getUriForFile(context,
                                context.packageName+".fileprovider",local)
                            val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,file.mediaType)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            try {context.startActivity(Intent.createChooser(intent,"Открыть файл"))}
                            catch (_:Exception) {state.notice="На телефоне нет программы для открытия этого типа файла"}
                        }}
                    }){Text("Открыть")}
                    TextButton(enabled=!state.busy,onClick={toSave=file;save.launch(file.fileName)}) {
                        Text("Сохранить")
                    }
                    if (file.uploaderId==me || room.isOwner) {
                        TextButton(enabled=!state.busy,onClick={toDelete=file}) {
                            Text("Удалить",color=warn)
                        }
                    }
                }
            }
        }
    }
    if(toDelete!=null) AlertDialog(onDismissRequest={toDelete=null},
        title={Text("Удалить вложение?")},
        text={Text("Файл «${toDelete?.fileName}» будет удалён из общего хранилища комнаты.")},
        confirmButton={TextButton(onClick={
            val file=toDelete!!;toDelete=null
            scope.launch {state.perform {state.deleteAttachment(file)}}
        }){Text("Удалить",color=warn)}},
        dismissButton={TextButton(onClick={toDelete=null}){Text("Отмена")}})
}
