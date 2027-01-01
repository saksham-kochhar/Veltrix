package com.fragmentbuilds.cherryai

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.fragmentbuilds.cherryai.chathistorry.ChatHistoryStore
import com.fragmentbuilds.cherryai.notifications.AppForegroundHolder
import com.fragmentbuilds.cherryai.notifications.LocalNotificationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

class ImageDownloadWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val uid = inputData.getString("uid") ?: return@withContext Result.failure()
        val sessionId = inputData.getString("session") ?: return@withContext Result.failure()
        val id = inputData.getString("request") ?: return@withContext Result.failure()
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser?.uid != uid) return@withContext Result.failure()
        val context = applicationContext
        val session = ChatHistoryStore.findLocal(context, uid, sessionId) ?: return@withContext Result.failure()
        val message = session.messages.firstOrNull { it.imageJob?.requestId == id } ?: return@withContext Result.failure()
        val job = message.imageJob ?: return@withContext Result.failure()
        val client = ImageJobClient(auth, cherryAiViewModel.BACKEND_BASE)
        try {
            val file = message.attachments.firstOrNull()?.takeIf { ChatAttachmentStore.exists(context, it) }
            val response = if (job.pending) {
                client.awaitImage(context, uid, job, inputData.getBoolean("submit", false) && runAttemptCount == 0, file)
            } else message
            if (auth.currentUser?.uid != uid) return@withContext Result.failure()
            val saved = ChatHistoryStore.updateImage(context, uid, sessionId, response) ?: return@withContext Result.failure()
            if (response.attachments.isNotEmpty() && (file != null || job.pending)) {
                client.received(uid, job)
                if (file == null && !AppForegroundHolder.isForeground) {
                    LocalNotificationHelper.showFromPushData(context, mapOf(
                        "category" to "chat_updates", "event_id" to id, "session_id" to sessionId,
                        "title" to "Image ready", "body" to "Your image is saved in chat.", "route" to "home"
                    ))
                }
            }
            if (response.imageJob?.pending == true) return@withContext Result.retry()
            withTimeoutOrNull(15_000) { ChatHistoryStore.syncSessionToFirestore(uid, saved) }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun name(uid: String, id: String) = "image-$uid-$id"

        fun schedule(context: Context, uid: String, session: String, id: String, submit: Boolean) {
            val work = OneTimeWorkRequestBuilder<ImageDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .setInputData(workDataOf("uid" to uid, "session" to session, "request" to id, "submit" to submit))
                .addTag("images-$uid")
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(name(uid, id), ExistingWorkPolicy.KEEP, work)
        }
    }
}
