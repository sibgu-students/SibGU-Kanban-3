@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Mint
import com.students.sibgukanban.ui.Muted
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.isOverdue
import com.students.sibgukanban.ui.readDate
import com.students.sibgukanban.ui.components.TaskStatusBadge
import com.students.sibgukanban.ui.components.statusColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun DeadlineCalendarScreen(
    roomName: String,
    tasksWithDeadlines: List<KanbanTask>,
    onBack: () -> Unit,
    onOpenTask: (KanbanTask) -> Unit,
) {
    val today = LocalDate.now()

    var month by remember {
        mutableStateOf(YearMonth.now())
    }

    var chosen by remember {
        mutableStateOf(LocalDate.now())
    }

    val byDate = remember(tasksWithDeadlines) {
        tasksWithDeadlines
            .mapNotNull { task ->
                readDate(task.dueAt)
                    ?.toLocalDate()
                    ?.let { date -> date to task }
            }
            .groupBy(
                keySelector = { it.first },
                valueTransform = { it.second }
            )
    }

    val monthLabel = remember(month) {
        month.atDay(1)
            .format(
                DateTimeFormatter.ofPattern(
                    "LLLL yyyy",
                    Locale("ru")
                )
            )
            .replaceFirstChar {
                it.titlecase(Locale("ru"))
            }
    }

    val selectedTasks = byDate[chosen]
        .orEmpty()
        .sortedBy {
            readDate(it.dueAt)?.toInstant()
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Верхняя панель.

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.semantics {
                    contentDescription = "Вернуться на доску"
                }
            ) {
                Text(
                    text = "‹",
                    color = Primary,
                    fontSize = 32.sp
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Календарь дедлайнов",
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )

                Text(
                    text = roomName,
                    fontSize = 12.sp,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            TextButton(
                onClick = {
                    val currentDate = LocalDate.now()
                    month = YearMonth.from(currentDate)
                    chosen = currentDate
                }
            ) {
                Text(
                    text = "Сегодня",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Календарь и список задач находятся
        // внутри одной прокручиваемой области.

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = 24.dp
            )
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 2.dp
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp)
                    ) {
                        // Переключение месяцев.

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    month = month.minusMonths(1)

                                    chosen = month.atDay(
                                        minOf(
                                            chosen.dayOfMonth,
                                            month.lengthOfMonth()
                                        )
                                    )
                                },
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        "Предыдущий месяц"
                                }
                            ) {
                                Text(
                                    text = "‹",
                                    color = Primary,
                                    fontSize = 28.sp
                                )
                            }

                            Text(
                                text = monthLabel,
                                color = Ink,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )

                            IconButton(
                                onClick = {
                                    month = month.plusMonths(1)

                                    chosen = month.atDay(
                                        minOf(
                                            chosen.dayOfMonth,
                                            month.lengthOfMonth()
                                        )
                                    )
                                },
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        "Следующий месяц"
                                }
                            ) {
                                Text(
                                    text = "›",
                                    color = Primary,
                                    fontSize = 28.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Названия дней недели.

                        Row(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(
                                "Пн", "Вт", "Ср", "Чт",
                                "Пт", "Сб", "Вс"
                            ).forEachIndexed { index, day ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (index >= 5)
                                            Danger
                                        else
                                            Muted
                                    )
                                }
                            }
                        }

                        val begin =
                            month.atDay(1).dayOfWeek.value - 1

                        val cells =
                            (begin + month.lengthOfMonth() + 6) / 7 * 7

                        // Сетка календаря.

                        repeat(cells / 7) { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                repeat(7) { weekday ->
                                    val day =
                                        week * 7 + weekday - begin + 1

                                    if (day in 1..month.lengthOfMonth()) {
                                        val date = month.atDay(day)

                                        CalendarDayCell(
                                            date = date,
                                            today = date == today,
                                            selected = date == chosen,
                                            tasks = byDate[date].orEmpty(),
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                chosen = date
                                            }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        HorizontalDivider(
                            color = Color(0xFFE9EDF5)
                        )

                        Spacer(Modifier.height(12.dp))

                        // Обозначения цветов.

                        Row(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CalendarLegend(
                                label = "К выполнению",
                                color = Primary,
                                modifier = Modifier.weight(1f)
                            )

                            CalendarLegend(
                                label = "В работе",
                                color = Color(0xFFAE743B),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CalendarLegend(
                                label = "Выполнена",
                                color = Mint,
                                modifier = Modifier.weight(1f)
                            )

                            CalendarLegend(
                                label = "Просрочено",
                                color = Danger,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Заголовок выбранной даты.

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = chosen.format(
                                DateTimeFormatter.ofPattern(
                                    "d MMMM yyyy",
                                    Locale("ru")
                                )
                            ),
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = Ink
                        )

                        Text(
                            text = if (chosen == today)
                                "Сегодня"
                            else
                                chosen.format(
                                    DateTimeFormatter.ofPattern(
                                        "EEEE",
                                        Locale("ru")
                                    )
                                ).replaceFirstChar {
                                    it.titlecase(Locale("ru"))
                                },
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        color = Color(0xFFE9EEFF),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "Задач: ${selectedTasks.size}",
                            modifier = Modifier.padding(
                                horizontal = 12.dp,
                                vertical = 6.dp
                            ),
                            color = Primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Пустой день.

            if (selectedTasks.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.White,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        Color(0xFFE5F6EF),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✓",
                                    fontSize = 24.sp,
                                    color = Mint,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Свободный день",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink
                            )

                            Text(
                                text = "На этот день дедлайнов нет",
                                color = Muted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Задачи выбранного дня.

            items(
                items = selectedTasks,
                key = { it.id }
            ) { task ->
                CalendarTaskCard(
                    task = task,
                    onClick = {
                        onOpenTask(task)
                    }
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    today: Boolean,
    selected: Boolean,
    tasks: List<KanbanTask>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = tasks.map { task ->
        if (isOverdue(task)) Danger
        else statusColor(task.status)
    }.distinct()

    val shape = RoundedCornerShape(11.dp)

    val background = when {
        selected -> Primary
        today -> Color(0xFFE9EEFF)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .padding(1.dp)
            .height(48.dp)
            .clip(shape)
            .background(background)
            .then(
                if (today && !selected) {
                    Modifier.border(
                        1.dp,
                        Primary,
                        shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription =
                    "$date, задач: ${tasks.size}" +
                            if (today) ", сегодня" else ""
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight =
                    if (selected || today)
                        FontWeight.Bold
                    else
                        FontWeight.Normal,
                color = if (selected)
                    Color.White
                else
                    Ink
            )

            // Цветные точки по статусам задач.

            Row(
                modifier = Modifier.height(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                colors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(
                                color = color,
                                shape = CircleShape
                            )
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        0.5.dp,
                                        Color.White,
                                        CircleShape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )

        Text(
            text = label,
            fontSize = 11.sp,
            color = Muted
        )
    }
}

@Composable
private fun CalendarTaskCard(
    task: KanbanTask,
    onClick: () -> Unit
) {
    val overdue = isOverdue(task)

    val color = if (overdue) {
        Danger
    } else {
        statusColor(task.status)
    }

    val time = readDate(task.dueAt)
        ?.format(
            DateTimeFormatter.ofPattern("HH:mm")
        ) ?: "—"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = time,
                modifier = Modifier.width(48.dp),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = color
            )

            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .background(
                        color,
                        RoundedCornerShape(4.dp)
                    )
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (overdue) {
                    Surface(
                        color = Color(0xFFFCE8EB),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "Просрочено",
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Danger
                        )
                    }
                }

                TaskStatusBadge(task.status)

                if (task.assigneeId != null) {
                    Text(
                        text = task.assigneeName,
                        color = Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "›",
                fontSize = 25.sp,
                color = Muted
            )
        }
    }
}

@Preview(
    name = "Календарь",
    showBackground = true,
    widthDp = 390,
    heightDp = 800
)
@Composable
private fun DeadlineCalendarScreenPreview() {
    ScreenPreview {
        DeadlineCalendarScreen(
            roomName = PreviewData.room.name,
            tasksWithDeadlines = PreviewData.tasks,
            onBack = {},
            onOpenTask = {}
        )
    }
}
