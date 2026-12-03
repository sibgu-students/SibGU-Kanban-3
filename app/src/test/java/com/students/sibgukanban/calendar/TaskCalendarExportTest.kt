package com.students.sibgukanban.calendar

import com.students.sibgukanban.model.KanbanTask
import com.students.sibgukanban.ui.BoardUiState
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCalendarExportTest {
    private val now = Instant.parse("2026-12-04T00:00:00Z")

    @Test
    fun exportsOnlyTasksMatchingBoardFiltersAndSkipsMissingDeadlines() {
        val board = BoardUiState(
            tasks = listOf(
                task("chosen"),
                task("also-chosen", "2026-12-06T09:00:00+07:00"),
                task("no-deadline", dueAt = null),
                task("invalid-deadline", dueAt = "2026-12-05"),
                task("another-assignee").copy(assigneeId = "other"),
                task("done").copy(status = "done"),
                task("todo").copy(status = "todo"),
                task("hidden").copy(hidden = true),
            ),
            statusFilter = "doing",
            onlyMine = true,
            personalHideDone = true,
        )

        val export = requireNotNull(exportTasksToCalendar(board.visibleTasks("me"), now))

        assertEquals(2, export.eventCount)
        assertEquals(2, export.skippedCount)
        assertEquals(2, export.content.lineSequence().count { it == "BEGIN:VEVENT" })
        assertTrue(export.content.contains("UID:chosen@sibgu-kanban\r\n"))
        assertTrue(export.content.contains("UID:also-chosen@sibgu-kanban\r\n"))
        assertTrue(export.content.contains("DTSTART:20261206T020000Z\r\n"))
        assertTrue(export.content.contains("DTSTART:20261205T110000Z\r\n"))
        assertTrue(export.content.contains("DTEND:20261205T113000Z\r\n"))
        assertTrue(export.content.contains("DTSTAMP:20261204T000000Z\r\n"))
        assertFalse(export.content.contains("another-assignee"))
        assertFalse(export.content.contains("UID:hidden@"))
    }

    @Test
    fun preservesUnicodeAndEscapesTextWhileFoldingLinesByUtf8Bytes() {
        val title = "Задача ☕🗓️ ".repeat(20)
        val export = requireNotNull(exportTasksToCalendar(
            listOf(task("first").copy(title = title, description = "Строка, список; путь\\файл\r\nСледующая")),
            now,
        ))

        val physicalLines = export.content.split("\r\n")
        assertTrue(physicalLines.all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertTrue(physicalLines.any { it.startsWith(" ") })
        val unfolded = export.content.replace("\r\n ", "")
        assertTrue(unfolded.contains("SUMMARY:$title\r\n"))
        assertTrue(unfolded.contains("DESCRIPTION:Строка\\, список\\; путь\\\\файл\\nСледующая\r\n"))
        assertTrue(unfolded.endsWith("END:VCALENDAR\r\n"))
    }

    @Test
    fun noCalendarIsCreatedWhenNothingHasAUsableDeadline() {
        assertNull(exportTasksToCalendar(emptyList(), now))
        assertNull(exportTasksToCalendar(listOf(task("first", dueAt = null)), now))
    }

    private fun task(id: String, dueAt: String? = "2026-12-05T18:00:00+07:00") = KanbanTask(
        id = id,
        roomId = "room",
        title = "Задача $id",
        description = "",
        status = "doing",
        creatorId = "me",
        creatorName = "Автор",
        assigneeId = "me",
        assigneeName = "Исполнитель",
        hidden = false,
        createdAt = "",
        dueAt = dueAt,
    )
}
