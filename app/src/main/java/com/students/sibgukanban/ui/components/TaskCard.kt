@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.components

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
import com.students.sibgukanban.ui.readDate
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Существующие функции сохраняются:
// они используются на других экранах приложения.

internal fun statusText(status: String): String = when (status) {
    "todo" -> "К выполнению"
    "doing" -> "В работе"
    "done" -> "Выполнена"
    else -> status
}

internal fun statusColor(status: String): Color = when (status) {
    "todo" -> Primary
    "doing" -> Color(0xFFAE743B)
    else -> Mint
}

internal fun displayDate(iso: String): String = try {
    OffsetDateTime.parse(iso)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
} catch (_: Exception) {
    iso.take(16).replace("T", " ")
}

// Дополнительные функции исключительно для оформления.

internal fun taskStatusBackground(status: String): Color =
    when (status) {
        "todo" -> Color(0xFFE9EEFF)
        "doing" -> Color(0xFFFFF0DE)
        "done" -> Color(0xFFDDF6EE)
        else -> Color(0xFFF0F2F6)
    }

internal fun nameInitials(name: String): String {
    return name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .map { it.take(1).uppercase(Locale.ROOT) }
        .joinToString("")
        .ifBlank { "?" }
}

@Composable
internal fun TaskStatusBadge(status: String) {
    Surface(
        color = taskStatusBackground(status),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(
                        color = statusColor(status),
                        shape = CircleShape
                    )
            )

            Text(
                text = statusText(status),
                color = statusColor(status),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
internal fun TaskCard(
    task: KanbanTask,
    onClick: () -> Unit
) {
    val assigned = task.assigneeId != null

    val assignee = if (assigned) {
        task.assigneeName.ifBlank { "Участник" }
    } else {
        "Не назначен"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Статус задачи.

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaskStatusBadge(task.status)

                Spacer(Modifier.weight(1f))

                if (task.hidden) {
                    Surface(
                        color = Color(0xFFFCE8EB),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Скрыта",
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 4.dp
                            ),
                            color = Danger,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(Modifier.width(8.dp))
                }

                Text(
                    text = "›",
                    color = Muted,
                    fontSize = 26.sp
                )
            }

            // Название задачи.

            Text(
                text = task.title,
                fontSize = 17.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Описание задачи.

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Дедлайн.

            task.dueAt?.let { deadline ->
                TaskDeadlineBlock(
                    task = task,
                    deadline = deadline
                )
            }

            HorizontalDivider(
                color = Color(0xFFE9EDF5)
            )

            // Исполнитель.

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (assigned)
                                Color(0xFFE9EEFF)
                            else
                                Color(0xFFF0F2F6)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (assigned)
                            nameInitials(assignee)
                        else
                            "—",
                        color = if (assigned) Primary else Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Исполнитель",
                        fontSize = 11.sp,
                        color = Muted
                    )

                    Text(
                        text = assignee,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskDeadlineBlock(
    task: KanbanTask,
    deadline: String
) {
    val date = readDate(deadline)
    val overdue = isOverdue(task)

    val approaching = task.status != "done" &&
            date != null &&
            !overdue &&
            Duration.between(
                Instant.now(),
                date.toInstant()
            ) <= Duration.ofHours(24)

    val completed = task.status == "done"

    val background = when {
        completed -> Color(0xFFE5F6EF)
        overdue -> Color(0xFFFCE8EB)
        approaching -> Color(0xFFFFF0DE)
        else -> Color(0xFFF0F4FF)
    }

    val foreground = when {
        completed -> Color(0xFF238F79)
        overdue -> Danger
        approaching -> Color(0xFFAE743B)
        else -> Primary
    }

    val label = when {
        completed -> "Срок задачи"
        overdue -> "Просрочено"
        approaching -> "Дедлайн приближается"
        else -> "Дедлайн"
    }

    val symbol = when {
        completed -> "✓"
        overdue -> "!"
        approaching -> "!"
        else -> "◷"
    }

    val dateLabel = if (date != null) {
        val pattern =
            if (date.year == ZonedDateTime.now().year)
                "d MMMM, HH:mm"
            else
                "d MMMM yyyy, HH:mm"

        date.format(
            DateTimeFormatter.ofPattern(
                pattern,
                Locale("ru")
            )
        )
    } else {
        displayDate(deadline)
    }

    // Цветной информационный блок.

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(
                    foreground.copy(alpha = 0.12f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = foreground
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = foreground
            )

            Text(
                text = dateLabel,
                fontSize = 12.sp,
                color = foreground
            )
        }
    }
}
