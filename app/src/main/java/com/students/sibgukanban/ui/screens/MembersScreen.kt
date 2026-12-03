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
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.RoomMember
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.components.ConfirmAction
import com.students.sibgukanban.ui.components.DangerButton
import com.students.sibgukanban.ui.components.FormDialog
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.SurfaceCard

@Composable
internal fun MembersScreen(
    room: Room,
    members: List<RoomMember>,
    onBack: () -> Unit,
    onCopyInviteCode: () -> Unit,
    onRename: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onRotateCode: () -> Unit,
    onLeave: () -> Unit,
    onDeleteRoom: () -> Unit,
){
    var dialog by remember{mutableStateOf("")}
    var text by remember{mutableStateOf("")}
    var target by remember{mutableStateOf("")}
    PageLayout("Команда и настройки",room.name,onBack={onBack()}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Hint("Код приглашения")
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(room.inviteCode,Modifier.weight(1f),fontSize=24.sp,
                        fontWeight=FontWeight.Bold,letterSpacing=2.sp,color=Primary)
                    TextButton(onClick=onCopyInviteCode){Text("Копировать")}
                }
                Hint("Передайте этот код одногруппнику, чтобы он вошёл в комнату.")
            }
            Spacer(Modifier.height(16.dp))
            Text("Участники · ${members.size}",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
            Spacer(Modifier.height(8.dp))
            members.forEach { member ->
                SurfaceCard(Modifier.padding(bottom=9.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)) {
                            Text(member.name,fontWeight=FontWeight.SemiBold,color=Ink)
                            Hint(member.email)
                            Hint(if(member.isOwner)"Владелец" else "Участник")
                        }
                        if(room.isOwner && !member.isOwner) {
                            TextButton(onClick={target=member.userId;dialog="remove"}){
                                Text("Исключить",color=Danger)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if(room.isOwner) {
                Text("Управление комнатой",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
                Spacer(Modifier.height(10.dp))
                OutlineButton("Изменить название",Modifier.fillMaxWidth()){text=room.name;dialog="rename"}
                Spacer(Modifier.height(4.dp))
                OutlineButton("Обновить код приглашения",Modifier.fillMaxWidth()){dialog="rotate_code"}
                Spacer(Modifier.height(4.dp))
                DangerButton("Удалить всю комнату") {dialog="delete_room"}
            } else {
                DangerButton("Покинуть комнату") {dialog="leave"}
            }
        }
    }
    when(dialog){
        "rename" -> FormDialog("Новое название","Название комнаты",text,
            onValue={text=it},onDismiss={dialog=""},onConfirm={
                dialog="";onRename(text)
            })
        "rotate_code","remove","leave","delete_room" -> ConfirmAction(
            title=when(dialog){
                "rotate_code"->"Обновить код приглашения?"
                "remove"->"Исключить участника?"
                "leave"->"Покинуть комнату?"
                else->"Удалить комнату навсегда?"
            },
            description=when(dialog){
                "rotate_code"->"Старый код перестанет работать. Все участники останутся."
                "remove"->"Активные задачи участника снова станут свободными."
                "leave"->"Ваши активные задачи освободятся."
                else->"«${room.name}» и ВСЕ задачи будут удалены у всех участников без восстановления."
            }, dangerous=dialog!="rotate_code",onDismiss={dialog=""},onConfirm={
                val action=dialog
                dialog=""
                when (action) {
                    "remove" -> onRemoveMember(target)
                    "rotate_code" -> onRotateCode()
                    "leave" -> onLeave()
                    "delete_room" -> onDeleteRoom()
                }
            })
    }
}

@Preview(name = "Участники", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun MembersScreenPreview() {
    ScreenPreview {
        MembersScreen(
            room = PreviewData.room, members = PreviewData.members, onBack = {},
            onCopyInviteCode = {}, onRename = {}, onRemoveMember = {}, onRotateCode = {},
            onLeave = {}, onDeleteRoom = {},
        )
    }
}
