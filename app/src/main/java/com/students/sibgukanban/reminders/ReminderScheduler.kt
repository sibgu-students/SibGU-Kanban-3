package com.students.sibgukanban.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.students.sibgukanban.MainActivity
import com.students.sibgukanban.R
import com.students.sibgukanban.model.UserProfile
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Локальные приблизительные напоминания, не требующие платного сервера. */
object ReminderScheduler {
    const val CHANNEL_ID = "kanban_work_periods"
    private const val PREF = "kanban_work_reminders"
    private const val ACTION = "com.students.sibgukanban3.WORK_REMINDER"

    fun applyProfile(context: Context, profile: UserProfile) {
        context.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit()
            .putString("days",profile.workDays.joinToString(","))
            .putInt("start",profile.workStart).putInt("end",profile.workEnd)
            .putBoolean("enabled",profile.reminders).apply()
        schedule(context)
    }

    fun clear(context:Context) {
        context.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().clear().apply()
        cancel(context,0)
        cancel(context,1)
    }

    private fun pending(context:Context,kind:Int): PendingIntent {
        val intent=Intent(context,ReminderReceiver::class.java).setAction(ACTION).putExtra("kind",kind)
        return PendingIntent.getBroadcast(context,1100+kind,intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancel(context:Context,kind:Int) {
        val alarms=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.cancel(pending(context,kind))
    }

    fun schedule(context:Context) {
        cancel(context,0);cancel(context,1)
        val settings=context.getSharedPreferences(PREF,Context.MODE_PRIVATE)
        if (!settings.getBoolean("enabled",false)) return
        val days=settings.getString("days","")!!.split(",")
            .mapNotNull { it.toIntOrNull() }.toSet()
        if(days.isEmpty()) return
        val start=settings.getInt("start",1020)
        val end=settings.getInt("end",1260)
        val alarms=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now=System.currentTimeMillis()
        for(kind in 0..1) {
            val minute=if(kind==0) start else end
            var next:Long?=null
            for(offset in 0..8) {
                val date=LocalDate.now().plusDays(offset.toLong())
                if(date.dayOfWeek.value !in days) continue
                val epoch=date.atTime(LocalTime.of(minute/60%24,minute%60))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if(epoch>now+1500) {next=epoch;break}
            }
            if(next!=null) alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pending(context,kind))
        }
    }

    fun show(context:Context,kind:Int) {
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID,"Рабочие часы Kanban",
                NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open=PendingIntent.getActivity(context,1001,Intent(context,MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=NotificationCompat.Builder(context,CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(if(kind==0) "Начало рабочего периода" else "Рабочий период завершён")
            .setContentText(if(kind==0) "Можно вернуться к задачам учебного проекта"
                            else "Пора отдохнуть. При необходимости работу можно продолжить")
            .setContentIntent(open).setAutoCancel(true).build()
        manager.notify(300+kind,n)
    }
}

class ReminderReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(intent.action=="com.students.sibgukanban3.WORK_REMINDER") {
            ReminderScheduler.show(context,intent.getIntExtra("kind",0))
            ReminderScheduler.schedule(context)
        }
    }
}

class BootReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        ReminderScheduler.schedule(context)
    }
}
