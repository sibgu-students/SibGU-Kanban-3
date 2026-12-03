package com.students.sibgukanban.calendar

import com.students.sibgukanban.model.KanbanTask
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

internal data class TaskCalendarExport(
    val content: String,
    val eventCount: Int,
    val skippedCount: Int,
)

private val calendarTime = DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'", Locale.ROOT)
    .withZone(ZoneOffset.UTC)

internal fun exportTasksToCalendar(
    tasks: List<KanbanTask>,
    generatedAt: Instant = Instant.now(),
): TaskCalendarExport? {
    val events = tasks.mapNotNull { task ->
        val deadline = task.dueAt ?: return@mapNotNull null
        try {
            task to OffsetDateTime.parse(deadline).toInstant()
        } catch (_: DateTimeParseException) {
            null
        }
    }
    if (events.isEmpty()) return null
    val timestamp = calendarTime.format(generatedAt)
    val content = buildString {
        appendCalendarLine("BEGIN:VCALENDAR")
        appendCalendarLine("VERSION:2.0")
        appendCalendarLine("PRODID:-//SibGU Kanban//Task Calendar Export//RU")
        events.forEach { (task, start) ->
            appendCalendarLine("BEGIN:VEVENT")
            appendCalendarLine("UID:${task.id.escapeCalendarText()}@sibgu-kanban")
            appendCalendarLine("DTSTAMP:$timestamp")
            appendCalendarLine("DTSTART:${calendarTime.format(start)}")
            appendCalendarLine("DTEND:${calendarTime.format(start.plusSeconds(30 * 60L))}")
            appendCalendarLine("SUMMARY:${task.title.escapeCalendarText()}")
            if (task.description.isNotBlank()) {
                appendCalendarLine("DESCRIPTION:${task.description.escapeCalendarText()}")
            }
            appendCalendarLine("END:VEVENT")
        }
        appendCalendarLine("END:VCALENDAR")
    }
    return TaskCalendarExport(content, events.size, tasks.size - events.size)
}

private fun String.escapeCalendarText(): String = filter { char ->
    char == '\n' || char == '\r' || char == '\t' || (char >= ' ' && char != '\u007f')
}
    .replace("\\", "\\\\")
    .replace("\r\n", "\\n")
    .replace("\r", "\\n")
    .replace("\n", "\\n")
    .replace(",", "\\,")
    .replace(";", "\\;")

private fun StringBuilder.appendCalendarLine(line: String) {
    var offset = 0
    var lineBytes = 0
    while (offset < line.length) {
        val codePoint = line.codePointAt(offset)
        val bytes = when {
            codePoint <= 0x7f -> 1
            codePoint <= 0x7ff -> 2
            codePoint <= 0xffff -> 3
            else -> 4
        }
        if (lineBytes + bytes > 75) {
            append("\r\n ")
            lineBytes = 1
        }
        appendCodePoint(codePoint)
        lineBytes += bytes
        offset += Character.charCount(codePoint)
    }
    append("\r\n")
}
