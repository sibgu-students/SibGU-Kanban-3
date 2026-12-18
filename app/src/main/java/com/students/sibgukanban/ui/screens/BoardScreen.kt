
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.model.Room
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Muted
import com.students.sibgukanban.ui.components.EmptyContent
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.TaskCard
import kotlin.math.roundToInt

@Composable
internal fun BoardScreen(
    room: Room,
    tasks: List<KanbanTask>,
    visibleTasks: List<KanbanTask>,
    canExportCalendar: Boolean,
    onExportCalendar: () -> Unit,
    statusFilter: String,
    onlyMine: Boolean,
    personalHideDone: Boolean,
    hiddenList: Boolean,
    onBack: () -> Unit,
    onShowMembers: () -> Unit,
    onNewTask: () -> Unit,
    onShowCalendar: () -> Unit,
    onStatusFilter: (String) -> Unit,
    onOnlyMine: (Boolean) -> Unit,
    onPersonalHideDone: (Boolean) -> Unit,
    onToggleHidden: () -> Unit,
    onResetFilters: () -> Unit,
    onOpenTask: (KanbanTask) -> Unit,
) {
    // Подсчёт задач без учёта скрытых.

    val count = { s: String ->
        tasks.count {
            !it.hidden && it.status == s
        }
    }

    val todoCount = count("todo")
    val doingCount = count("doing")
    val doneCount = count("done")

    PageLayout(
        room.name,
        "Комната • ${if (room.isOwner) "Владелец" else "Участник"}",
        onBack = { onBack() },
        trailing = {
            TextButton(
                onClick = { onShowMembers() }
            ) {
                Text("Команда")
            }
        }
    ) {

        // Вся доска прокручивается вместе: сводка, фильтры и задачи.
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 30.dp)
        ) {
            item(key = "board_controls") {
                Column(Modifier.fillMaxWidth()) {
                    // НОВОЕ: индикатор прогресса проекта.

                    ProjectProgressCard(
                        todoCount = todoCount,
                        doingCount = doingCount,
                        doneCount = doneCount
                    )

                    Spacer(Modifier.height(12.dp))

                    // Существующие три карточки счётчиков.
                    // Оставлены без визуальных изменений.

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        CountCard(
                            "К выполнению",
                            todoCount,
                            Color(0xFFE8EEFA),
                            Modifier.weight(1f)
                        )

                        CountCard(
                            "В работе",
                            doingCount,
                            Color(0xFFFFF0DE),
                            Modifier.weight(1f)
                        )

                        CountCard(
                            "Выполнена",
                            doneCount,
                            Color(0xFFDDF6EE),
                            Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Кнопки создания задачи и календаря.

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrimaryButton(
                            "+ Новая задача",
                            modifier = Modifier.weight(1f)
                        ) {
                            onNewTask()
                        }

                        OutlineButton(
                            "Календарь",
                            modifier = Modifier.weight(1f)
                        ) {
                            onShowCalendar()
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Существующие фильтры по статусам.

                    Row(
                        Modifier.horizontalScroll(
                            rememberScrollState()
                        ),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf(
                            "all" to "Все",
                            "todo" to "К выполнению",
                            "doing" to "В работе",
                            "done" to "Выполнена"
                        ).forEach { (key, label) ->

                            FilterChip(
                                selected = statusFilter == key,
                                onClick = {
                                    onStatusFilter(key)
                                },
                                label = {
                                    Text(label)
                                }
                            )
                        }
                    }

                    // Персональные фильтры.

                    Row(
                        Modifier.horizontalScroll(
                            rememberScrollState()
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = onlyMine,
                            onCheckedChange = {
                                onOnlyMine(it)
                            }
                        )

                        Text(
                            "Только мои",
                            fontSize = 13.sp
                        )

                        Spacer(Modifier.width(10.dp))

                        Checkbox(
                            checked = personalHideDone,
                            onCheckedChange = {
                                onPersonalHideDone(it)
                            }
                        )

                        Text(
                            "Скрыть выполненные",
                            fontSize = 13.sp
                        )
                    }

                    // Заголовок задач, экспорт и скрытые задачи.

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (hiddenList)
                                    "Скрытые задачи"
                                else
                                    "Задачи",
                                modifier = Modifier.weight(
                                    1f,
                                    fill = false
                                ),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            TextButton(
                                onClick = onExportCalendar,
                                enabled = canExportCalendar,
                                contentPadding = PaddingValues(
                                    horizontal = 4.dp
                                )
                            ) {
                                Text("(экспорт)")
                            }
                        }

                        TextButton(
                            onClick = onToggleHidden
                        ) {
                            Text(
                                if (hiddenList)
                                    "← На доску"
                                else
                                    "Скрытые (${tasks.count { it.hidden }})"
                            )
                        }
                    }

                    // Пустое состояние.

                    if (visibleTasks.isEmpty()) {
                        EmptyContent(
                            "Нет подходящих задач",
                            "Попробуйте убрать фильтры или добавьте новую задачу"
                        )

                        TextButton(
                            onClick = { onResetFilters() }
                        ) {
                            Text("Сбросить фильтры")
                        }
                    }
                }
            }

            items(
                visibleTasks,
                key = { it.id }
            ) { task ->

                TaskCard(task) {
                    onOpenTask(task)
                }
            }
        }
    }
}

// ======================================================
// НОВЫЙ КОМПОНЕНТ: ИНДИКАТОР ПРОГРЕССА ПРОЕКТА
// ======================================================

@Composable
private fun ProjectProgressCard(
    todoCount: Int,
    doingCount: Int,
    doneCount: Int
) {
    val total = todoCount + doingCount + doneCount

    val remaining = todoCount + doingCount

    val doneFraction = if (total > 0) {
        doneCount.toFloat() / total.toFloat()
    } else {
        0f
    }

    val doingFraction = if (total > 0) {
        doingCount.toFloat() / total.toFloat()
    } else {
        0f
    }

    val percentage =
        (doneFraction * 100).roundToInt()

    val completed = total > 0 && doneCount == total

    // Цвета сегментов прогресса.

    val doneColor = Color(0xFF27B3A0)
    val doingColor = Color(0xFFEAAF60)
    val todoColor = Color(0xFF8DA5F4)
    val emptyColor = Color(0xFFE9EDF5)

    val percentageColor = if (total == 0) {
        Muted
    } else {
        Color(0xFF238F79)
    }

    // Плавная анимация изменения прогресса.

    val animatedDone by animateFloatAsState(
        targetValue = doneFraction,
        animationSpec = tween(durationMillis = 500),
        label = "DoneProgress"
    )

    val animatedDoing by animateFloatAsState(
        targetValue = doingFraction,
        animationSpec = tween(durationMillis = 500),
        label = "DoingProgress"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (completed)
                Color(0xFFF0FAF6)
            else
                Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        ),
        border = BorderStroke(
            1.dp,
            if (completed)
                Color(0xFFC7EBDD)
            else
                Color(0xFFE8ECF4)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // Заголовок и процент выполнения.

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement =
                        Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Прогресс проекта",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )

                    Text(
                        text = "Выполнено $doneCount из $total задач",
                        fontSize = 12.sp,
                        color = Muted
                    )
                }

                Text(
                    text = "$percentage%",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = percentageColor
                )
            }

            // Трёхцветная полоса прогресса.
            // Зелёный — выполненные.
            // Оранжевый — в работе.
            // Синий — к выполнению.

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .semantics {
                        contentDescription =
                            "Прогресс проекта: $percentage процентов. " +
                                    "Выполнено: $doneCount. " +
                                    "В работе: $doingCount. " +
                                    "К выполнению: $todoCount."
                    }
            ) {
                // Фоновая полоса.

                drawRect(
                    color = emptyColor
                )

                if (total > 0) {
                    val doneWidth =
                        size.width *
                                animatedDone.coerceIn(0f, 1f)

                    val doingWidth = (
                            size.width *
                                    animatedDoing.coerceIn(0f, 1f)
                            ).coerceAtMost(
                            size.width - doneWidth
                        )

                    val todoWidth = (
                            size.width -
                                    doneWidth -
                                    doingWidth
                            ).coerceAtLeast(0f)

                    // Выполненные задачи.

                    if (doneWidth > 0f) {
                        drawRect(
                            color = doneColor,
                            topLeft = Offset.Zero,
                            size = Size(
                                doneWidth,
                                size.height
                            )
                        )
                    }

                    // Задачи в работе.

                    if (doingWidth > 0f) {
                        drawRect(
                            color = doingColor,
                            topLeft = Offset(
                                doneWidth,
                                0f
                            ),
                            size = Size(
                                doingWidth,
                                size.height
                            )
                        )
                    }

                    // Задачи к выполнению.

                    if (todoWidth > 0f) {
                        drawRect(
                            color = todoColor,
                            topLeft = Offset(
                                doneWidth + doingWidth,
                                0f
                            ),
                            size = Size(
                                todoWidth,
                                size.height
                            )
                        )
                    }
                }
            }

            // Дополнительная информация под полосой.

            Text(
                text = when {
                    total == 0 ->
                        "Добавьте первую задачу проекта"

                    completed ->
                        "✓ Все задачи выполнены!"

                    else ->
                        "Осталось выполнить: $remaining"
                },
                fontSize = 12.sp,
                fontWeight = if (completed)
                    FontWeight.SemiBold
                else
                    FontWeight.Normal,
                color = if (completed)
                    Color(0xFF238F79)
                else
                    Muted
            )
        }
    }
}

// ======================================================
// СУЩЕСТВУЮЩИЕ КАРТОЧКИ СЧЁТЧИКОВ
// ======================================================

@Composable
private fun CountCard(
    text: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(13.dp))
            .background(color)
            .padding(10.dp)
    ) {
        Text(
            "$count",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Ink
        )

        Text(
            text,
            fontSize = 11.sp,
            color = Ink,
            maxLines = 2,
            lineHeight = 14.sp
        )
    }
}

// ======================================================
// ПРЕДВАРИТЕЛЬНЫЙ ПРОСМОТР ДОСКИ
// ======================================================

@Preview(
    name = "Доска",
    showBackground = true,
    widthDp = 390,
    heightDp = 800
)
@Composable
private fun BoardScreenPreview() {
    ScreenPreview {
        BoardScreen(
            room = PreviewData.room,
            tasks = PreviewData.tasks,
            visibleTasks = PreviewData.tasks,
            canExportCalendar = true,
            onExportCalendar = {},
            statusFilter = "all",
            onlyMine = false,
            personalHideDone = false,
            hiddenList = false,
            onBack = {},
            onShowMembers = {},
            onNewTask = {},
            onShowCalendar = {},
            onStatusFilter = {},
            onOnlyMine = {},
            onPersonalHideDone = {},
            onToggleHidden = {},
            onResetFilters = {},
            onOpenTask = {},
        )
    }
}
