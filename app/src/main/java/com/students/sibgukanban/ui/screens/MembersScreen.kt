
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.model.RoomMember
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Muted
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.components.ConfirmAction
import com.students.sibgukanban.ui.components.FormDialog
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.nameInitials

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
) {
    var dialog by remember {
        mutableStateOf("")
    }

    var text by remember {
        mutableStateOf("")
    }

    var target by remember {
        mutableStateOf("")
    }

    val sortedMembers = remember(members) {
        members.sortedByDescending { it.isOwner }
    }

    PageLayout(
        title = "Команда",
        subtitle = room.name,
        onBack = onBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Блок приглашения в комнату.

            InviteCodeCard(
                inviteCode = room.inviteCode,
                onCopy = onCopyInviteCode
            )

            // Заголовок списка участников.

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Участники",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )

                Spacer(Modifier.weight(1f))

                Surface(
                    color = Color(0xFFE9EEFF),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = "Всего: ${members.size}",
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 6.dp
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Primary
                    )
                }
            }

            // Общая карточка участников.

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                ),
                border = BorderStroke(
                    1.dp,
                    Color(0xFFE8ECF4)
                )
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = 14.dp,
                        vertical = 4.dp
                    )
                ) {
                    if (sortedMembers.isEmpty()) {
                        Text(
                            text = "Участники не найдены",
                            modifier = Modifier.padding(16.dp),
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }

                    sortedMembers.forEachIndexed { index, member ->
                        key(member.userId) {
                            MemberRow(
                                member = member,
                                canRemove =
                                    room.isOwner && !member.isOwner,
                                onRemove = {
                                    target = member.userId
                                    dialog = "remove"
                                }
                            )

                            if (index != sortedMembers.lastIndex) {
                                HorizontalDivider(
                                    color = Color(0xFFE9EDF5)
                                )
                            }
                        }
                    }
                }
            }

            // Настройки владельца комнаты.

            if (room.isOwner) {
                Text(
                    text = "Настройки комнаты",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 1.dp
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 14.dp
                        )
                    ) {
                        RoomSettingRow(
                            symbol = "✎",
                            title = "Изменить название",
                            subtitle = room.name,
                            onClick = {
                                text = room.name
                                dialog = "rename"
                            }
                        )

                        HorizontalDivider(
                            color = Color(0xFFE9EDF5)
                        )

                        RoomSettingRow(
                            symbol = "↻",
                            title = "Обновить код приглашения",
                            subtitle =
                                "Старый код перестанет работать",
                            onClick = {
                                dialog = "rotate_code"
                            }
                        )
                    }
                }

                // Опасная операция.

                RoomDangerAction(
                    symbol = "!",
                    title = "Удалить всю комнату",
                    subtitle =
                        "Комната и все её задачи будут удалены",
                    onClick = {
                        dialog = "delete_room"
                    }
                )
            } else {
                // Обычному участнику доступен
                // только выход из комнаты.

                RoomDangerAction(
                    symbol = "↪",
                    title = "Покинуть комнату",
                    subtitle =
                        "Ваши активные задачи освободятся",
                    onClick = {
                        dialog = "leave"
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    // Существующая логика диалогов сохранена.

    when (dialog) {
        "rename" -> FormDialog(
            title = "Новое название",
            label = "Название комнаты",
            value = text,
            onValue = {
                text = it
            },
            onDismiss = {
                dialog = ""
            },
            onConfirm = {
                dialog = ""
                onRename(text)
            }
        )

        "rotate_code",
        "remove",
        "leave",
        "delete_room" -> ConfirmAction(
            title = when (dialog) {
                "rotate_code" ->
                    "Обновить код приглашения?"

                "remove" ->
                    "Исключить участника?"

                "leave" ->
                    "Покинуть комнату?"

                else ->
                    "Удалить комнату навсегда?"
            },
            description = when (dialog) {
                "rotate_code" ->
                    "Старый код перестанет работать. " +
                            "Все участники останутся."

                "remove" ->
                    "Активные задачи участника снова " +
                            "станут свободными."

                "leave" ->
                    "Ваши активные задачи освободятся."

                else ->
                    "«${room.name}» и ВСЕ задачи будут " +
                            "удалены у всех участников " +
                            "без восстановления."
            },
            dangerous = dialog != "rotate_code",
            onDismiss = {
                dialog = ""
            },
            onConfirm = {
                val action = dialog
                dialog = ""

                when (action) {
                    "remove" -> onRemoveMember(target)
                    "rotate_code" -> onRotateCode()
                    "leave" -> onLeave()
                    "delete_room" -> onDeleteRoom()
                }
            }
        )
    }
}

@Composable
private fun InviteCodeCard(
    inviteCode: String,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFE9EEFF))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(
                        Color(0xFFD6E0FF),
                        RoundedCornerShape(13.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    color = Primary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Пригласить в команду",
                    fontSize = 16.sp,
                    color = Primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Отправьте код одногруппникам",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = 6.dp,
                    top = 8.dp,
                    bottom = 8.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = inviteCode,
                    modifier = Modifier.weight(1f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    color = Primary
                )

                TextButton(
                    onClick = onCopy,
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                        vertical = 6.dp
                    )
                ) {
                    Text(
                        text = "Копировать",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Text(
            text = "По этому коду можно присоединиться " +
                    "к вашей комнате.",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun MemberRow(
    member: RoomMember,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    var menuExpanded by remember {
        mutableStateOf(false)
    }

    val avatarBackground = if (member.isOwner) {
        Color(0xFFE9EEFF)
    } else {
        Color(0xFFE0F4EE)
    }

    val avatarForeground = if (member.isOwner) {
        Primary
    } else {
        Color(0xFF238F79)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Аватар из инициалов.

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(avatarBackground),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = nameInitials(member.name),
                color = avatarForeground,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        // Информация об участнике.

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = member.name,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (member.email.isNotBlank()) {
                Text(
                    text = member.email,
                    fontSize = 12.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                color = if (member.isOwner)
                    Color(0xFFE9EEFF)
                else
                    Color(0xFFF0F2F6),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = if (member.isOwner)
                        "Владелец"
                    else
                        "Участник",
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 4.dp
                    ),
                    color = if (member.isOwner)
                        Primary
                    else
                        Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Обозначение владельца.

        if (member.isOwner) {
            Surface(
                color = Color(0xFFFFF0DE),
                shape = CircleShape
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .semantics {
                            contentDescription =
                                "Владелец комнаты"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "★",
                        fontSize = 17.sp,
                        color = Color(0xFFAE743B)
                    )
                }
            }
        }

        // Меню доступно только владельцу
        // и только у обычных участников.

        if (canRemove) {
            Box {
                IconButton(
                    onClick = {
                        menuExpanded = true
                    },
                    modifier = Modifier.semantics {
                        contentDescription =
                            "Действия с участником ${member.name}"
                    }
                ) {
                    Text(
                        text = "⋮",
                        fontSize = 24.sp,
                        color = Muted,
                        fontWeight = FontWeight.Bold
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = {
                        menuExpanded = false
                    }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Исключить участника",
                                color = Danger
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomSettingRow(
    symbol: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    Color(0xFFE9EEFF),
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = Primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Ink
            )

            Text(
                text = subtitle,
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Text(
            text = "›",
            color = Muted,
            fontSize = 25.sp
        )
    }
}

@Composable
private fun RoomDangerAction(
    symbol: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFCE8EB))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    Danger.copy(alpha = 0.12f),
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = Danger,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Danger
            )

            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Danger
            )
        }

        Text(
            text = "›",
            fontSize = 24.sp,
            color = Danger
        )
    }
}

@Preview(
    name = "Участники",
    showBackground = true,
    widthDp = 390,
    heightDp = 800
)
@Composable
private fun MembersScreenPreview() {
    ScreenPreview {
        MembersScreen(
            room = PreviewData.room,
            members = PreviewData.members,
            onBack = {},
            onCopyInviteCode = {},
            onRename = {},
            onRemoveMember = {},
            onRotateCode = {},
            onLeave = {},
            onDeleteRoom = {}
        )
    }
}
