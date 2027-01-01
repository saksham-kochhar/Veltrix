package com.fragmentbuilds.cherryai

import android.content.Context
import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal class ImageApiError(val status: Int, message: String) : IOException(message)

internal class ImageJobClient(private val auth: FirebaseAuth, private val base: String) {
    private suspend fun request(uid: String, path: String, body: JSONObject? = null): JSONObject {
        val user = auth.currentUser?.takeIf { it.uid == uid } ?: throw ImageApiError(401, "Sign in again")
        val token = user.getIdToken(false).await().token ?: throw ImageApiError(401, "Sign in again")
        return withContext(Dispatchers.IO) {
            val connection = URL("$base/v1/$path").openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    connection.requestMethod = "POST"
                    connection.setRequestProperty("Content-Type", "application/json")
                    val bytes = body.toString().toByteArray()
                    connection.setFixedLengthStreamingMode(bytes.size)
                    connection.outputStream.use { it.write(bytes) }
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    val error = runCatching { JSONObject(detail.orEmpty()).opt("detail") as? String }.getOrNull()
                    throw ImageApiError(code, error ?: "Image request unavailable")
                }
                JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun submit(context: Context, uid: String, job: ImageJob): JSONObject {
        val body = withContext(Dispatchers.IO) {
            JSONObject().put("request_id", job.requestId).put("model", job.model.ifBlank { null })
                .put("action", job.action).put("prompt", job.prompt).put("aspect_ratio", job.aspectRatio)
                .put("attachments", ChatAttachmentStore.payload(context, job.inputs))
        }
        return request(uid, "images", body)
    }

    private suspend fun status(uid: String, job: ImageJob) = request(uid, "images/${job.requestId}")

    suspend fun received(uid: String, job: ImageJob) {
        request(uid, "images/${job.requestId}/received", JSONObject())
    }

    suspend fun awaitImage(context: Context, uid: String, job: ImageJob, submitFirst: Boolean,
                           existing: ChatAttachment?): Response {
        var send = submitFirst
        var failures = 0
        var retried = false
        var downloaded = existing
        var resolvedModel = job.model
        val start = android.os.SystemClock.elapsedRealtime()
        fun result(text: String, pending: Boolean = false) = Response(
            text, "Model", attachments = listOfNotNull(downloaded),
            imageJob = job.copy(model = resolvedModel, pending = pending,
                inputs = if (pending && downloaded == null) job.inputs else emptyList())
        )
        while (true) {
            try {
                val response = if (send) submit(context, uid, job) else status(uid, job)
                send = false
                val state = response.getString("state")
                resolvedModel = response.optString("model", resolvedModel)
                when (state) {
                    "failed" -> return result(response.optString("error", "Image generation failed"))
                    "submission_unknown" -> {
                        if (retried) return result("Submission needs review. Check again later.", pending = true)
                        retried = true
                        send = true
                    }
                    "completed", "cost_pending" -> {
                        val link = response.optJSONArray("urls")?.optString(0).orEmpty()
                        val expiry = response.optLong("expires_at", Long.MAX_VALUE)
                        if (downloaded == null && response.optString("delivery") == "expired") {
                            return result("Image expired before download")
                        }
                        if (downloaded == null && link.isNotBlank() && expiry > System.currentTimeMillis() / 1000) {
                            downloaded = withContext(Dispatchers.IO) { GeneratedImageStore.download(context, job, link) }
                        }
                        if (downloaded != null) {
                            if (state == "completed") return result("Image ready")
                            return result("Image ready · cost pending", pending = true)
                        }
                        if (response.optString("delivery") in setOf("received", "unavailable")) {
                            return result("Image unavailable on this device")
                        }
                    }
                }
                failures = 0
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: ImageApiError) {
                if (error.status == 404 && !send && !retried) {
                    send = true
                } else if (error.status in 400..499 && send && !retried) {
                    return result(error.message ?: "Image request declined")
                } else {
                    failures++
                    send = false
                }
            } catch (error: IllegalStateException) {
                if (error.message?.endsWith("is not on this device") == true) {
                    return result("Input image is missing on this device", pending = retried)
                }
                failures++
                send = false
            } catch (error: Exception) {
                failures++
                send = false
            }
            if (failures >= 3) return result("Connection interrupted. Retrying…", pending = true)
            kotlinx.coroutines.delay(if (android.os.SystemClock.elapsedRealtime() - start < 30_000) 3_000 else 10_000)
        }
    }

    suspend fun report(context: Context, job: ImageJob, file: ChatAttachment, reason: String, note: String) {
        val uid = auth.currentUser?.uid.orEmpty()
        val copy = withContext(Dispatchers.IO) { GeneratedImageStore.reportCopy(context, file) }
        request(uid, "reports", JSONObject().put("request_id", job.requestId)
            .put("model", job.model).put("prompt", job.prompt).put("reason", reason)
            .put("note", note).put("image", Base64.encodeToString(copy, Base64.NO_WRAP)))
    }
}
