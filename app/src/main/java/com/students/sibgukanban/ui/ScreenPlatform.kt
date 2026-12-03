package com.students.sibgukanban.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.UserProfile
import java.time.*
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale

internal fun readDate(raw:String?): ZonedDateTime? = try {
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

fun addTaskToCalendar(context: Context, task: KanbanTask, notify: (String) -> Unit) {
    val deadline = readDate(task.dueAt)?.toInstant()
    if (deadline == null) {
        notify(
            if (task.dueAt.isNullOrBlank()) "Сначала установите дедлайн задачи"
            else "Не удалось прочитать дедлайн. Выберите дату и время заново."
        )
        return
    }

    val start = deadline.toEpochMilli()
    val draft = Intent(Intent.ACTION_INSERT)
        .putExtra(CalendarContract.Events.TITLE, task.title)
        .putExtra(CalendarContract.Events.DESCRIPTION, task.description)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 30L * 60L * 1000L)
    val events = CalendarContract.Events.CONTENT_URI
    val candidates = listOf(
        Intent(draft).setDataAndType(events, "vnd.android.cursor.dir/event"),
        draft.setData(events),
    )

    var denied = false
    for (intent in candidates) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Different calendar apps can register different intent filters.
        } catch (_: SecurityException) {
            denied = true
        }
    }

    notify(
        if (denied) "Android не разрешил открыть редактор события календаря."
        else "На телефоне нет приложения, которое может открыть форму добавления события."
    )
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

internal fun openDownloadedAttachment(
    context: Context,
    attachment: OpenAttachment,
    onFailure: (String) -> Unit,
) {
    try {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", attachment.file)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, attachment.mediaType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Открыть файл"))
    } catch (_: android.content.ActivityNotFoundException) {
        onFailure("На телефоне нет программы для открытия этого типа файла")
    } catch (_: IllegalArgumentException) {
        onFailure("Не удалось открыть скачанный файл")
    }
}
