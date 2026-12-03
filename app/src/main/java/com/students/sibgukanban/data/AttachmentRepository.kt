package com.students.sibgukanban.data

import android.net.Uri
import com.students.sibgukanban.model.Attachment
import java.io.File

internal interface AttachmentRepository {
    suspend fun listAttachments(roomId: String, taskId: String): List<Attachment>
    suspend fun uploadAttachment(roomId: String, taskId: String, uri: Uri)
    suspend fun deleteAttachment(attachment: Attachment)
    suspend fun downloadToCache(attachment: Attachment): File
    suspend fun downloadToUri(attachment: Attachment, uri: Uri)
}
