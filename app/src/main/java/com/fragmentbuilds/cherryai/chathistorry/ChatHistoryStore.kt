package com.fragmentbuilds.cherryai.chathistorry

import android.content.Context
import com.fragmentbuilds.cherryai.Response
import com.fragmentbuilds.cherryai.ImageJob
import android.util.AtomicFile
import com.fragmentbuilds.cherryai.ChatAttachment
import com.fragmentbuilds.cherryai.MediaLibrary
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ChatHistoryStore {

    private const val MAX_LOCAL_SESSIONS = 5

    /** Stay under Firestore's 1 MiB document limit. Messages live in one array field. */
    private const val MAX_CHAT_DOCUMENT_BYTES = 900_000

    fun chatsCollection(uid: String) =
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("chats")

    /** @return null on success, or a short user-facing error message. */
    suspend fun syncSessionToFirestore(uid: String, session: ChatSession): String? {
        if (chatPayloadBytes(session) > MAX_CHAT_DOCUMENT_BYTES) {
            return "This chat is too long to save online. Start a new chat to keep going."
        }
        return try {
            chatsCollection(uid)
                .document(session.id)
                .set(sessionToMap(session))
                .await()
            null
        } catch (e: FirebaseFirestoreException) {
            when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Chat couldn't sync — update Firestore rules for users/{uid}/chats"
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Chat saved offline — will sync when you're back online"
                else -> "Chat sync failed: ${e.code}"
            }
        } catch (e: Exception) {
            "Chat sync failed: ${e.message ?: "unknown error"}"
        }
    }

    private fun fileFor(context: Context, uid: String): File =
        File(context.filesDir, "chat_history_$uid.json")

    @Synchronized
    fun loadLocal(context: Context, uid: String): List<ChatSession> {
        val file = fileFor(context, uid)
        if (!file.exists()) return emptyList()
        return try {
            parseSessions(JSONArray(AtomicFile(file).readFully().decodeToString()))
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveLocal(context: Context, uid: String, sessions: List<ChatSession>) {
        val top = retainedSessions(sessions)
        val array = JSONArray()
        top.forEach { array.put(sessionToJson(it)) }
        val file = AtomicFile(fileFor(context, uid))
        val output = file.startWrite()
        try {
            output.write(array.toString().toByteArray())
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }

    @Synchronized
    fun upsertLocal(context: Context, uid: String, session: ChatSession): List<ChatSession> {
        MediaLibrary.record(context, uid, session.messages)
        val existing = loadLocal(context, uid).toMutableList()
        val index = existing.indexOfFirst { it.id == session.id }
        if (index >= 0) existing[index] = keepImageResults(existing[index], session)
        else existing.add(session)
        val trimmed = retainedSessions(existing)
        saveLocal(context, uid, trimmed)
        return trimmed
    }

    @Synchronized
    fun updateImage(context: Context, uid: String, sessionId: String, result: Response): ChatSession? {
        val current = findLocal(context, uid, sessionId) ?: return null
        val messages = current.messages.toMutableList()
        val index = messages.indexOfFirst { it.imageJob?.requestId == result.imageJob?.requestId }
        if (index < 0) return null
        messages[index] = result
        val updated = current.copy(messages = messages, lastMessage = messages.last().message,
            updatedAt = System.currentTimeMillis())
        upsertLocal(context, uid, updated)
        return updated
    }

    /** Chat stays usable while an image is made, so a save can carry an older copy of its message. */
    internal fun keepImageResults(saved: ChatSession, incoming: ChatSession): ChatSession {
        val results = saved.messages
            .filter { it.imageJob != null && (it.attachments.isNotEmpty() || !it.imageJob.pending) }
            .associateBy { it.imageJob!!.requestId }
        return incoming.copy(messages = incoming.messages.map { message ->
            val stale = message.imageJob?.pending == true && message.attachments.isEmpty()
            if (stale) results[message.imageJob!!.requestId] ?: message else message
        })
    }

    private fun retainedSessions(sessions: List<ChatSession>): List<ChatSession> {
        val sorted = sessions.sortedByDescending { it.updatedAt }
        return sorted.filterIndexed { index, session ->
            index < MAX_LOCAL_SESSIONS || session.messages.any { it.imageJob?.pending == true }
        }
    }

    fun findLocal(context: Context, uid: String, sessionId: String): ChatSession? =
        loadLocal(context, uid).find { it.id == sessionId }

    private fun chatPayloadBytes(session: ChatSession): Int {
        var bytes = 512
        listOf(
            session.id,
            session.title,
            session.summary,
            session.lastMessage,
            session.compactedSummary
        ).forEach { bytes += it.toByteArray(Charsets.UTF_8).size }
        session.messages.forEach { message ->
            bytes += message.message.toByteArray(Charsets.UTF_8).size
            bytes += message.Role.toByteArray(Charsets.UTF_8).size
            bytes += 48
            if (message.imageJob != null) bytes += 256
            message.attachments.forEach { attachment ->
                bytes += 96
                listOf(attachment.id, attachment.type, attachment.name, attachment.mimeType).forEach {
                    bytes += it.toByteArray(Charsets.UTF_8).size
                }
            }
        }
        return bytes
    }

    fun sessionToMap(session: ChatSession): Map<String, Any> = mapOf(
        "id" to session.id,
        "title" to session.title,
        "summary" to session.summary,
        "lastMessage" to session.lastMessage,
        "updatedAt" to session.updatedAt,
        "createdAt" to session.createdAt,
        "titleRefined" to session.titleRefined,
        "compactedSummary" to session.compactedSummary,
        "summarizedUntilMessage" to session.summarizedUntilMessage,
        "messagesSinceSummary" to session.messagesSinceSummary,
        "messages" to session.messages.map { message -> buildMap<String, Any> {
            put("message", message.message)
            put("Role", message.Role)
            put("attachments", message.attachments.map { mapOf("id" to it.id, "type" to it.type, "name" to it.name, "mime_type" to it.mimeType, "size" to it.size) })
            // Enough to report the image later. The prompt and inputs stay on the phone.
            message.imageJob?.let { job ->
                put("imageJob", mapOf("id" to job.requestId, "action" to job.action,
                    "model" to job.model, "aspect" to job.aspectRatio))
            }
        } }
    )

    fun sessionFromMap(data: Map<String, Any?>): ChatSession {
        val messagesRaw = data["messages"] as? List<*> ?: emptyList<Any>()
        val messages = messagesRaw.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            Response(
                message = map["message"]?.toString() ?: "",
                Role = map["Role"]?.toString() ?: "Model",
                imageJob = (map["imageJob"] as? Map<*, *>)?.let { job ->
                    job["id"]?.toString()?.let { id ->
                        ImageJob(id, job["action"]?.toString() ?: "generate", "",
                            job["model"]?.toString().orEmpty(), job["aspect"]?.toString() ?: "1:1",
                            emptyList(), pending = false)
                    }
                },
                attachments = (map["attachments"] as? List<*>)?.mapNotNull attachment@{ raw ->
                    val item = raw as? Map<*, *> ?: return@attachment null
                    ChatAttachment(item["id"]?.toString() ?: return@attachment null, item["type"]?.toString() ?: "image", item["name"]?.toString() ?: "attachment", item["mime_type"]?.toString() ?: "application/octet-stream", (item["size"] as? Number)?.toLong() ?: 0L)
                } ?: emptyList()
            )
        }
        val updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        return ChatSession(
            id = data["id"]?.toString() ?: "",
            title = data["title"]?.toString() ?: "New chat",
            summary = data["summary"]?.toString() ?: "",
            lastMessage = data["lastMessage"]?.toString() ?: "",
            updatedAt = updatedAt,
            titleRefined = data["titleRefined"] as? Boolean ?: false,
            compactedSummary = data["compactedSummary"]?.toString() ?: "",
            summarizedUntilMessage = (data["summarizedUntilMessage"] as? Number)?.toInt() ?: 0,
            messagesSinceSummary = (data["messagesSinceSummary"] as? Number)?.toInt() ?: 0,
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: updatedAt,
            messages = messages
        )
    }

    fun summaryFromMap(data: Map<String, Any?>, cachedLocally: Boolean): ChatSessionSummary {
        val compacted = data["compactedSummary"]?.toString().orEmpty()
        val summary = data["summary"]?.toString().orEmpty()
        return ChatSessionSummary(
            id = data["id"]?.toString() ?: "",
            title = data["title"]?.toString() ?: "New chat",
            summary = summary.ifBlank { compacted },
            lastMessage = data["lastMessage"]?.toString() ?: "",
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L,
            cachedLocally = cachedLocally,
            compactedSummary = compacted
        )
    }

    private fun List<ChatAttachment>.toJson() = JSONArray().also { array ->
        forEach { file ->
            array.put(JSONObject().put("id", file.id).put("type", file.type).put("name", file.name)
                .put("mime_type", file.mimeType).put("size", file.size))
        }
    }

    private fun JSONArray?.files(): List<ChatAttachment> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index ->
            val file = optJSONObject(index) ?: return@mapNotNull null
            ChatAttachment(file.optString("id"), file.optString("type", "image"),
                file.optString("name", "attachment"), file.optString("mime_type", "application/octet-stream"),
                file.optLong("size"))
        }
    }

    // The retry payload and prompt are device-local. Firestore receives only result metadata.
    internal fun ImageJob.toJson() = JSONObject()
        .put("id", requestId).put("action", action).put("prompt", prompt)
        .put("model", model).put("aspect", aspectRatio).put("inputs", inputs.toJson())
        .put("pending", pending).put("startedAt", startedAt)

    internal fun JSONObject.toImageJob() = ImageJob(
        getString("id"), getString("action"), getString("prompt"), getString("model"),
        getString("aspect"), optJSONArray("inputs").files(), optBoolean("pending"),
        optLong("startedAt", System.currentTimeMillis())
    )

    internal fun sessionToJson(session: ChatSession): JSONObject {
        val messages = JSONArray()
        session.messages.forEach { msg ->
            messages.put(
                JSONObject()
                    .put("message", msg.message)
                    .put("Role", msg.Role)
                    .put("error", msg.error)
                    .put("imageJob", msg.imageJob?.toJson())
                    .put("attachments", msg.attachments.toJson())
            )
        }
        return JSONObject()
            .put("id", session.id)
            .put("title", session.title)
            .put("summary", session.summary)
            .put("lastMessage", session.lastMessage)
            .put("updatedAt", session.updatedAt)
            .put("createdAt", session.createdAt)
            .put("titleRefined", session.titleRefined)
            .put("compactedSummary", session.compactedSummary)
            .put("summarizedUntilMessage", session.summarizedUntilMessage)
            .put("messagesSinceSummary", session.messagesSinceSummary)
            .put("messages", messages)
    }

    internal fun parseSessions(array: JSONArray): List<ChatSession> {
        val result = mutableListOf<ChatSession>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val messagesArr = obj.optJSONArray("messages") ?: JSONArray()
            val messages = mutableListOf<Response>()
            for (j in 0 until messagesArr.length()) {
                val m = messagesArr.getJSONObject(j)
                messages.add(
                    Response(
                        message = m.optString("message"),
                        Role = m.optString("Role", "Model"),
                        error = if (m.isNull("error")) null else m.optString("error"),
                        imageJob = m.optJSONObject("imageJob")?.toImageJob(),
                        attachments = m.optJSONArray("attachments").files()
                    )
                )
            }
            val updatedAt = obj.optLong("updatedAt")
            result.add(
                ChatSession(
                    id = obj.optString("id"),
                    title = obj.optString("title", "New chat"),
                    summary = obj.optString("summary"),
                    lastMessage = obj.optString("lastMessage"),
                    updatedAt = updatedAt,
                    titleRefined = obj.optBoolean("titleRefined", false),
                    compactedSummary = obj.optString("compactedSummary"),
                    summarizedUntilMessage = obj.optInt("summarizedUntilMessage", 0),
                    messagesSinceSummary = obj.optInt("messagesSinceSummary", 0),
                    createdAt = obj.optLong("createdAt", updatedAt),
                    messages = messages
                )
            )
        }
        return result
    }
}
