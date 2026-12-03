package com.students.sibgukanban.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.OutputStream
import java.util.UUID
import com.students.sibgukanban.BuildConfig
import com.students.sibgukanban.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Только Publishable key. Ни service_role, ни secret key здесь быть не должно. */
internal class SupabaseApi(private val context: Context) :
    SessionRepository, ProfileRepository, RoomRepository, TaskRepository, AttachmentRepository {
    private val session = SessionState(PreferenceSessionStorage(context))
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    override val configured: Boolean get() = baseUrl.startsWith("https://") &&
            !baseUrl.contains("YOUR_PROJECT") && publishableKey.isNotBlank() &&
            !publishableKey.contains("REPLACE_ME")

    override val hasSession: Boolean get() = session.hasSession

    override suspend fun restoreSession() = withContext(Dispatchers.IO) {
        session.restore(epochSeconds(), ::renewTokens)
    }

    private fun epochSeconds(): Long = System.currentTimeMillis() / 1000

    private fun readTokens(json: JSONObject): SessionTokens? {
        val expiresAt = json.optLong("expires_at").takeIf { it > 0 }
            ?: json.optLong("expires_in").takeIf { it > 0 }?.let { epochSeconds() + it }
        return SessionTokens.from(json.nullableString("access_token"), json.nullableString("refresh_token"), expiresAt)
    }

    override fun signOut() {
        session.clear()
    }

    private data class Response(val code: Int, val body: String)

    private fun requestOnce(path: String, payload: JSONObject?, token: String?, method: String = "POST"): Response {
        if (!configured) throw IOException("Supabase не настроен. Откройте local.properties и заполните два параметра.")
        val url = URL(baseUrl + path)
        val connection = (url.openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", publishableKey)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
            connection.doOutput = true
            connection.outputStream.use { stream ->
                stream.write((payload ?: JSONObject()).toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return Response(code, body)
        } finally {
            connection.disconnect()
        }
    }

    private fun errorMessage(response: Response): String {
        val text = response.body
        val message = runCatching {
            val objectValue = JSONObject(text)
            listOf("msg", "message", "error_description", "error")
                .firstNotNullOfOrNull { key -> objectValue.optString(key).takeIf { it.isNotBlank() } }
        }.getOrNull() ?: text.take(200)
        return when (response.code) {
            400 -> if (message.contains("invalid login", true)) "Неверная почта или пароль" else message
            401 -> "Сессия истекла или доступ запрещён. Войдите снова."
            403 -> "Недостаточно прав для выполнения действия"
            429 -> "Слишком много запросов. Попробуйте позднее."
            else -> "Ошибка ${response.code}: $message"
        }
    }

    private fun parse(response: Response): Any {
        if (response.code !in 200..299) throw IOException(errorMessage(response))
        if (response.body.isBlank()) return JSONObject()
        return JSONTokener(response.body).nextValue()
    }

    private fun renewTokens(refreshToken: String): SessionTokens {
        val response = requestOnce("/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", refreshToken), null)
        if (response.code in 400..499) {
            val errorCode = runCatching { JSONObject(response.body).optString("error_code") }.getOrNull()
            if (errorCode in setOf(
                    "refresh_token_not_found", "refresh_token_already_used", "session_expired", "session_not_found",
                )
            ) {
                throw SessionExpiredException()
            }
        }
        return readTokens(parse(response) as JSONObject) ?: throw IOException("Не удалось обновить авторизацию")
    }

    private fun authenticated(path: String, payload: JSONObject = JSONObject(), method: String = "POST"): Any {
        val previous = session.requireSession()
        var response = requestOnce(path, payload, previous.tokens.accessToken, method)
        if (response.code == 401) {
            val refreshed = session.refresh(previous, ::renewTokens)
            response = requestOnce(path, payload, refreshed.tokens.accessToken, method)
        }
        return parse(response)
    }

    private suspend fun rpc(name: String, payload: JSONObject = JSONObject()): Any =
        withContext(Dispatchers.IO) { authenticated("/rest/v1/rpc/$name", payload) }

    override suspend fun login(email: String, password: String) = withContext(Dispatchers.IO) {
        val response = requestOnce("/auth/v1/token?grant_type=password",
            JSONObject().put("email", email.trim()).put("password", password), null)
        val tokens = readTokens(parse(response) as JSONObject)
            ?: throw IOException("Supabase не вернул токены авторизации")
        session.replace(tokens)
    }

    /** True = вход уже есть; false = требуется подтверждение email. */
    override suspend fun signup(name: String, email: String, password: String): Boolean = withContext(Dispatchers.IO) {
        val response = requestOnce("/auth/v1/signup", JSONObject()
            .put("email", email.trim()).put("password", password)
            .put("data", JSONObject().put("display_name", name.trim())), null)
        val tokens = readTokens(parse(response) as JSONObject) ?: return@withContext false
        session.replace(tokens)
        true
    }

    override suspend fun sendPasswordReset(email: String) = withContext(Dispatchers.IO) {
        val redirect = "sibgukanban3://reset-password"
        val path = "/auth/v1/recover?redirect_to=" + java.net.URLEncoder.encode(redirect, "UTF-8")
        parse(requestOnce(path, JSONObject().put("email", email.trim()), null))
        Unit
    }

    /** При открытии ссылки из письма токены находятся во фрагменте deep link. */
    override fun useResetTokens(access: String, refresh: String) {
        val tokens = SessionTokens.from(access, refresh) ?: throw IOException("Ссылка восстановления повреждена")
        session.replace(tokens, remember = false)
    }

    override suspend fun changePassword(newPassword: String) = withContext(Dispatchers.IO) {
        authenticated("/auth/v1/user", JSONObject().put("password", newPassword), "PUT")
        Unit
    }

    override suspend fun ensureProfile(name: String?): UserProfile {
        val data = JSONObject()
        if (name != null) data.put("p_name", name)
        return (rpc("kanban_ensure_profile", data) as JSONObject).asProfile()
    }
    override suspend fun getProfile(): UserProfile = (rpc("kanban_get_profile") as JSONObject).asProfile()
    override suspend fun listRooms(): List<Room> =
        (rpc("kanban_list_rooms") as JSONArray).mapObjects { it.asRoom() }
    override suspend fun createRoom(name: String): Room = (rpc("kanban_create_room",
        JSONObject().put("p_name",name)) as JSONObject).asRoom()
    override suspend fun joinRoom(code: String): Room {
        val answer = rpc("kanban_join_room", JSONObject().put("p_code", code)) as JSONObject
        if (answer.has("error")) throw IOException(answer.getString("error"))
        return answer.asRoom()
    }
    override suspend fun getRoom(id: String): Room = (rpc("kanban_get_room",
        JSONObject().put("p_room_id",id)) as JSONObject).asRoom()
    override suspend fun listMembers(id: String): List<RoomMember> = (rpc("kanban_list_members",
        JSONObject().put("p_room_id",id)) as JSONArray).mapObjects { it.asMember() }
    override suspend fun listTasks(id: String): List<KanbanTask> = (rpc("kanban_list_tasks",
        JSONObject().put("p_room_id",id)) as JSONArray).mapObjects { it.asTask() }

    override suspend fun taskAction(roomId: String, action: String, taskId: String?,
                           title: String?, description: String?,
                           dueAt: String?) {
        val data = JSONObject().put("p_room_id",roomId).put("p_action",action)
        if (taskId != null) data.put("p_task_id",taskId)
        if (title != null) data.put("p_title",title)
        if (description != null) data.put("p_description",description)
        if (action == "create" || action == "edit")
            data.put("p_due_at",dueAt ?: JSONObject.NULL)
        rpc("kanban_task_action",data)
    }
    override suspend fun roomAction(roomId: String, action: String, value: String?, memberId: String?) {
        val data = JSONObject().put("p_room_id",roomId).put("p_action",action)
        if (value != null) data.put("p_value",value)
        if (memberId != null) data.put("p_user_id",memberId)
        rpc("kanban_room_action",data)
    }

    override suspend fun saveWorkSchedule(days: Set<Int>, start: Int, end: Int, reminders: Boolean): UserProfile {
        val payload = JSONObject()
            .put("p_days", JSONArray(days.sorted()))
            .put("p_start",start).put("p_end",end).put("p_reminders",reminders)
        return (rpc("kanban_save_work_schedule",payload) as JSONObject).asProfile()
    }

    override suspend fun listAttachments(roomId: String, taskId: String): List<Attachment> =
        (rpc("kanban_list_attachments",JSONObject()
            .put("p_room_id",roomId).put("p_task_id",taskId)) as JSONArray)
            .mapObjects { it.asAttachment() }

    private data class SelectedFile(val name: String, val mime: String, val size: Long)

    private fun fileInfo(uri: Uri): SelectedFile {
        var name = "attachment"
        var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameColumn >= 0) name = cursor.getString(nameColumn) ?: name
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn)
            }
        }
        return SelectedFile(name.take(255),
            context.contentResolver.getType(uri) ?: "application/octet-stream",size)
    }

    /** Загружает файл напрямую в приватный Storage от JWT пользователя, затем регистрирует метаданные. */
    override suspend fun uploadAttachment(roomId: String, taskId: String, uri: Uri): Unit =
        withContext(Dispatchers.IO) {
            val info = fileInfo(uri)
            val path = "$roomId/$taskId/${UUID.randomUUID()}"
            val endpoint = "/storage/v1/object/kanban-attachments/$path"
            val result = authenticatedFileRequest(endpoint, "POST", info.mime,
                { connection ->
                    if (info.size >= 0) connection.setFixedLengthStreamingMode(info.size)
                    else connection.setChunkedStreamingMode(65536)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        connection.outputStream.use { output -> input.copyTo(output) }
                    } ?: throw IOException("Не удалось открыть выбранный файл")
                })
            if (result.code !in 200..299) throw IOException(errorMessage(result))
            try {
                rpc("kanban_register_attachment",JSONObject()
                    .put("p_room_id",roomId).put("p_task_id",taskId)
                    .put("p_path",path).put("p_filename",info.name)
                    .put("p_media_type",info.mime).put("p_size",info.size.coerceAtLeast(0)))
            } catch (error: Exception) {
                runCatching { authenticatedFileRequest(endpoint,"DELETE",null,null) }
                throw error
            }
        }

    override suspend fun deleteAttachment(attachment: Attachment) {
        withContext(Dispatchers.IO) {
            val endpoint = "/storage/v1/object/kanban-attachments/${attachment.storagePath}"
            val result = authenticatedFileRequest(endpoint,"DELETE",null,null)
            if (result.code !in 200..299 && result.code != 404)
                throw IOException(errorMessage(result))
        }
        rpc("kanban_forget_attachment",JSONObject().put("p_attachment_id",attachment.id))
    }

    override suspend fun downloadToCache(attachment: Attachment): File = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir,"attachments").apply { mkdirs() }
        // Локальное имя не доверяем сетевому пути и не допускаем ../
        val suffix = attachment.fileName.substringAfterLast('.',"").take(12)
            .replace(Regex("[^A-Za-z0-9]"),"")
        val file = File(folder, attachment.id + (if (suffix.isNotBlank()) ".$suffix" else ""))
        file.outputStream().use { downloadFile(attachment,it) }
        file
    }

    override suspend fun downloadToUri(attachment: Attachment, uri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { downloadFile(attachment,it) }
            ?: throw IOException("Не удалось сохранить файл")
    }

    private fun downloadFile(attachment: Attachment, output: OutputStream) {
        val endpoint="/storage/v1/object/authenticated/kanban-attachments/${attachment.storagePath}"
        val previous = session.requireSession()
        var result = downloadOnce(endpoint, previous.tokens.accessToken, output)
        if (result.code == 401) {
            val refreshed = session.refresh(previous, ::renewTokens)
            // 401 не записывается в output: повторяем запрос.
            result = downloadOnce(endpoint, refreshed.tokens.accessToken, output)
        }
        if(result.code !in 200..299) throw IOException(errorMessage(result))
    }

    private fun downloadOnce(path: String, token: String, output: OutputStream): Response {
        val conn = (URL(baseUrl+path).openConnection() as HttpURLConnection)
        try {
            conn.connectTimeout=15000;conn.readTimeout=30000
            conn.setRequestProperty("apikey",publishableKey)
            conn.setRequestProperty("Authorization","Bearer $token")
            val code=conn.responseCode
            if(code in 200..299) conn.inputStream.use { it.copyTo(output) }
            val error=if(code !in 200..299) conn.errorStream?.bufferedReader()?.use{it.readText()}.orEmpty() else ""
            return Response(code,error)
        } finally { conn.disconnect() }
    }

    private fun authenticatedFileRequest(path: String, method: String, mime: String?,
                                         writer: ((HttpURLConnection)->Unit)?): Response {
        val previous = session.requireSession()
        var response = fileRequestOnce(path, method, mime, writer, previous.tokens.accessToken)
        if (response.code == 401) {
            val refreshed = session.refresh(previous, ::renewTokens)
            response = fileRequestOnce(path, method, mime, writer, refreshed.tokens.accessToken)
        }
        return response
    }

    private fun fileRequestOnce(path:String, method:String, mime:String?,
                                writer:((HttpURLConnection)->Unit)?,token:String):Response {
        val conn=(URL(baseUrl+path).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod=method
            conn.connectTimeout=15000;conn.readTimeout=45000
            conn.setRequestProperty("apikey",publishableKey)
            conn.setRequestProperty("Authorization","Bearer $token")
            conn.setRequestProperty("Accept","application/json")
            if (mime!=null) conn.setRequestProperty("Content-Type",mime)
            if (writer!=null) {
                conn.doOutput=true
                writer(conn)
            }
            val code=conn.responseCode
            val body=(if(code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return Response(code,body)
        } finally { conn.disconnect() }
    }
}
