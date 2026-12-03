@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.ui.Background
import com.students.sibgukanban.ui.Ink

@Composable
internal fun AppScaffold(
    busy: Boolean,
    offline: Boolean,
    notice: String,
    onDismissNotice: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Background).statusBarsPadding().navigationBarsPadding()) {
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (offline) {
            Text("Нет связи с сервером: данные могут быть устаревшими",
                Modifier.fillMaxWidth().background(Color(0xFFFFF1DE)).padding(10.dp),
                color=Ink, fontSize=12.sp)
        }
        if (notice.isNotBlank()) {
            Row(Modifier.fillMaxWidth().background(Color(0xFFE9EFFD)).padding(start=16.dp, end=6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(notice, Modifier.weight(1f).padding(vertical=10.dp), color=Ink, fontSize=13.sp)
                TextButton(onClick = onDismissNotice) { Text("Закрыть") }
            }
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
