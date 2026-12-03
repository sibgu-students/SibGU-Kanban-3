@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.UserProfile
import com.students.sibgukanban.ui.faint
import com.students.sibgukanban.ui.textColor

@Composable
internal fun WorkScheduleScreen(
    profile: UserProfile,
    startLabel: String,
    endLabel: String,
    reminders: Boolean,
    busy: Boolean,
    onBack: () -> Unit,
    onReminderToggle: (Boolean) -> Unit,
    onSave: (days: Set<Int>, start: String, end: String) -> Unit,
) {
    var days by remember(profile.id) { mutableStateOf(profile.workDays) }
    var start by remember(profile.id) {mutableStateOf(startLabel)}
    var end by remember(profile.id) {mutableStateOf(endLabel)}
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        TextButton(onClick={onBack()}){Text("‹ Профиль")}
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
            Switch(checked=reminders,onCheckedChange=onReminderToggle)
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
            onSave(days, start, end)
        },enabled=!busy,modifier=Modifier.fillMaxWidth()) {Text("Сохранить расписание")}
    }
}

@Preview(name = "Рабочее время", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun WorkScheduleScreenPreview() {
    ScreenPreview {
        WorkScheduleScreen(
            profile = PreviewData.profile, startLabel = "17:00", endLabel = "21:00",
            reminders = false, busy = false, onBack = {},
            onReminderToggle = {}, onSave = { _, _, _ -> },
        )
    }
}
