package com.fragmentbuilds.cherryai

import android.content.Context
import android.util.AtomicFile
import com.fragmentbuilds.cherryai.chathistorry.ChatHistoryStore
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

internal data class LibraryImage(val file: ChatAttachment, val job: ImageJob?)

/** Account-scoped references to originals. The five-chat cache can expire independently. */
internal object MediaLibrary {
    private val revision = MutableStateFlow(0L)
    val changes = revision.asStateFlow()

    private fun directory(context: Context, uid: String): File {
        require(uid.isNotBlank() && uid != "." && uid != ".." && '/' !in uid)
        return File(context.filesDir, "media/library/$uid")
    }

    @Synchronized
    fun record(context: Context, uid: String, messages: List<Response>) {
        val folder = directory(context, uid)
        var changed = false
        for (message in messages) {
            val job = message.imageJob
            val files = message.attachments + job?.inputs.orEmpty()
            for (file in files) {
                if (!ChatAttachmentStore.exists(context, file)) continue
                val entry = File(folder, file.id)
                if (entry.exists()) continue
                val data = JSONObject()
                    .put("id", file.id)
                    .put("type", file.type)
                    .put("name", file.name)
                    .put("mime", file.mimeType)
                    .put("size", file.size)
                if (job != null && job.requestId == file.id) {
                    val result = job.copy(inputs = emptyList(), pending = false)
                    data.put("job", with(ChatHistoryStore) { result.toJson() })
                }
                folder.mkdirs()
                val atomic = AtomicFile(entry)
                val stream = atomic.startWrite()
                try {
                    stream.write(data.toString().toByteArray())
                    atomic.finishWrite(stream)
                } catch (error: Exception) {
                    atomic.failWrite(stream)
                    throw error
                }
                if (file.type == "image") changed = true
            }
        }
        if (changed) revision.update { it + 1 }
    }

    @Synchronized
    fun load(context: Context, uid: String): List<LibraryImage> =
        entries(context, uid).filter { it.file.type == "image" }

    private fun entries(context: Context, uid: String): List<LibraryImage> {
        val entries = directory(context, uid).listFiles().orEmpty()
        return entries.mapNotNull { entry ->
            runCatching {
                val data = JSONObject(AtomicFile(entry).readFully().decodeToString())
                val file = ChatAttachment(
                    data.getString("id"), data.optString("type", "image"), data.getString("name"),
                    data.getString("mime"), data.getLong("size")
                )
                val original = ChatAttachmentStore.file(context, file) ?: return@mapNotNull null
                val job = with(ChatHistoryStore) { data.optJSONObject("job")?.toImageJob() }
                original.lastModified() to LibraryImage(file, job)
            }.getOrNull()
        }.sortedByDescending { it.first }.map { it.second }
    }

    @Synchronized
    fun deleteAccount(context: Context, uid: String) {
        entries(context, uid).forEach { ChatAttachmentStore.remove(context, it.file) }
        directory(context, uid).deleteRecursively()
        revision.update { it + 1 }
    }
}
