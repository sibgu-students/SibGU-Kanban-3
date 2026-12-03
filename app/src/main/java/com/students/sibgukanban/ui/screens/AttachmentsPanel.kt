@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.Attachment
import com.students.sibgukanban.ui.faint
import com.students.sibgukanban.ui.textColor
import com.students.sibgukanban.ui.warn

@Composable
internal fun AttachmentsPanel(
    files: List<Attachment>,
    busy: Boolean,
    canUpload: Boolean,
    canDelete: (Attachment) -> Boolean,
    onPickFile: () -> Unit,
    onOpenFile: (Attachment) -> Unit,
    onSaveFile: (Attachment) -> Unit,
    onDeleteFile: (Attachment) -> Unit,
) {
    var toDelete by remember {mutableStateOf<Attachment?>(null)}
        Card(colors=CardDefaults.cardColors(containerColor=Color.White),
        modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Вложения · ${files.size}",fontSize=17.sp,
                    fontWeight=FontWeight.Bold,color=textColor,modifier=Modifier.weight(1f))
                if(canUpload) TextButton(enabled=!busy,onClick=onPickFile) {
                    Text("+ Добавить")
                }
            }
            if(files.isEmpty()) Text("Пока нет прикреплённых файлов",color=faint,fontSize=13.sp)
            files.forEach {file ->
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Text(file.fileName,color=textColor,fontWeight=FontWeight.SemiBold,
                    maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("${file.byteSize/1024} КБ • ${file.mediaType}",fontSize=11.sp,color=faint)
                Row(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                    TextButton(enabled=!busy,onClick={
                        onOpenFile(file)
                    }){Text("Открыть")}
                    TextButton(enabled=!busy,onClick={onSaveFile(file)}) {
                        Text("Сохранить")
                    }
                    if (canDelete(file)) {
                        TextButton(enabled=!busy,onClick={toDelete=file}) {
                            Text("Удалить",color=warn)
                        }
                    }
                }
            }
        }
    }
    if(toDelete!=null) AlertDialog(onDismissRequest={toDelete=null},
        title={Text("Удалить вложение?")},
        text={Text("Файл «${toDelete?.fileName}» будет удалён из общего хранилища комнаты.")},
        confirmButton={TextButton(onClick={
            val file=toDelete!!;toDelete=null
            onDeleteFile(file)
        }){Text("Удалить",color=warn)}},
        dismissButton={TextButton(onClick={toDelete=null}){Text("Отмена")}})
}
