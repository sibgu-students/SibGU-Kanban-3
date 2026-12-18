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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.components.EmptyContent
import com.students.sibgukanban.ui.components.FormDialog
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.SurfaceCard

@Composable
internal fun HomeScreen(
    profileName: String?,
    rooms: List<Room>,
    onShowProfile: () -> Unit,
    onSelectRoom: (String) -> Unit,
    onCreateRoom: (String) -> Unit,
    onJoinRoom: (String) -> Unit,
) {
    var dialog by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    PageLayout("Мои комнаты", "Привет, ${profileName ?: "студент"}!",
        trailing={ TextButton(onClick={onShowProfile()}) {Text("Профиль")} }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Brush.horizontalGradient(listOf(Primary, Color(0xFF8F9FF4)))).padding(22.dp)) {
                        Column {
                            Text("Всё под рукой.\nВсё по делу.", fontSize=23.sp,lineHeight=28.sp,
                                color=Color.White,fontWeight=FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Создайте команду или присоединитесь по коду", color=Color.White)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        PrimaryButton("+ Создать",modifier=Modifier.weight(1f)) { value=""; dialog="create" }
                        OutlineButton("По коду",modifier=Modifier.weight(1f)) { value=""; dialog="join" }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Ваши комнаты · ${rooms.size}",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
                    Spacer(Modifier.height(10.dp))
                    if (rooms.isEmpty()) EmptyContent("Пока нет комнат","Создайте первую учебную команду")
                }
            }
            items(rooms,key={it.id}) { room ->
                SurfaceCard(Modifier.fillMaxWidth().clickable {
                    onSelectRoom(room.id)
                }) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE9F0FF)),contentAlignment=Alignment.Center) {
                            Text("▣",fontSize=22.sp,color=Primary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(room.name,fontWeight=FontWeight.Bold,color=Ink,maxLines=2)
                            Hint(if (room.isOwner) "Владелец" else "Участник")
                            Hint("Активных задач: ${room.activeCount}")
                        }
                        Text("›",fontSize=28.sp,color=Primary)
                    }
                }
            }
        }
    }
    if (dialog.isNotBlank()) FormDialog(
        title=if(dialog=="create") "Новая комната" else "Присоединиться по коду",
        label=if(dialog=="create") "Название комнаты" else "8-символьный код",
        value=value,onValue={value=it},
        onDismiss={dialog=""},confirmText="Продолжить",
        onConfirm={
            val mode=dialog
            dialog=""
            if (mode == "create") onCreateRoom(value) else onJoinRoom(value)
        })
}

@Preview(name = "Мои комнаты", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun HomeScreenPreview() {
    ScreenPreview {
        HomeScreen(
            profileName = PreviewData.profile.name, rooms = listOf(PreviewData.room),
            onShowProfile = {}, onSelectRoom = {}, onCreateRoom = {}, onJoinRoom = {},
        )
    }
}
