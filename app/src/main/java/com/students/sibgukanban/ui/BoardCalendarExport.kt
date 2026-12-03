package com.students.sibgukanban.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.students.sibgukanban.calendar.exportTasksToCalendar
import com.students.sibgukanban.model.KanbanTask
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BoardCalendarExport(
    visibleTasks: List<KanbanTask>,
    onNotice: (String) -> Unit,
    content: @Composable (canExport: Boolean, onExport: () -> Unit) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var preparingOrSaving by remember { mutableStateOf(false) }
    var pendingFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSummary by rememberSaveable { mutableStateOf("") }

    val saveCalendar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri ->
        val file = pendingFileName?.let { File(context.cacheDir, it) }
        val summary = pendingSummary
        pendingFileName = null
        pendingSummary = ""
        if (file != null && uri != null) {
            preparingOrSaving = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        file.inputStream().use { input ->
                            val destination = context.contentResolver.openOutputStream(uri)
                                ?: throw IOException("Не удалось открыть выбранный файл")
                            destination.use { output -> input.copyTo(output) }
                        }
                    }
                    onNotice(summary)
                } catch (_: IOException) {
                    onNotice("Не удалось сохранить файл .ics.")
                } catch (_: SecurityException) {
                    onNotice("Нет доступа к месту сохранения файла .ics.")
                } finally {
                    file.delete()
                    preparingOrSaving = false
                }
            }
        } else {
            file?.delete()
        }
    }

    val canExport = visibleTasks.isNotEmpty() && !preparingOrSaving && pendingFileName == null
    content(canExport) {
        if (preparingOrSaving || pendingFileName != null) return@content
        preparingOrSaving = true
        scope.launch {
            var stagedFile: File? = null
            try {
                val export = withContext(Dispatchers.IO) {
                    val calendar = exportTasksToCalendar(visibleTasks) ?: return@withContext null
                    val file = File.createTempFile("sibgu-calendar-", ".ics", context.cacheDir)
                    stagedFile = file
                    file.writeText(calendar.content, Charsets.UTF_8)
                    calendar
                }
                if (export == null) {
                    onNotice("У задач по выбранным фильтрам нет дедлайнов для экспорта.")
                    return@launch
                }

                pendingFileName = checkNotNull(stagedFile).name
                pendingSummary = "Файл .ics сохранён. Событий: ${export.eventCount}." +
                    if (export.skippedCount > 0) " Пропущено задач: ${export.skippedCount}." else ""
                saveCalendar.launch("sibgu-kanban-${LocalDate.now()}.ics")
                stagedFile = null
            } catch (_: ActivityNotFoundException) {
                onNotice("На телефоне нет приложения для выбора места сохранения файла.")
            } catch (_: IOException) {
                onNotice("Не удалось подготовить файл .ics.")
            } catch (_: SecurityException) {
                onNotice("Android не разрешил сохранить файл .ics.")
            } finally {
                stagedFile?.let { file ->
                    file.delete()
                    pendingFileName = null
                    pendingSummary = ""
                }
                preparingOrSaving = false
            }
        }
    }
}
