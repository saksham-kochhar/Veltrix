package com.fragmentbuilds.cherryai

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.*
import androidx.work.*
import com.fragmentbuilds.cherryai.notifications.LocalNotificationHelper
import com.fragmentbuilds.cherryai.notifications.NotificationChannels
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.UUID

enum class ModelPhase { Checking, Idle, Queued, Downloading, Waiting, Paused, Verifying, Ready, Failed }

data class ModelDownloadState(
    val phase: ModelPhase = ModelPhase.Checking,
    val bytes: Long = 0,
    val unmetered: Boolean = false,
    val reason: String? = null
) {
    val active get() = phase in listOf(ModelPhase.Queued, ModelPhase.Downloading, ModelPhase.Waiting)
    val busy get() = active || phase == ModelPhase.Checking || phase == ModelPhase.Verifying
    val progress get() = bytes.toFloat() / OfflineModel.size
    val percent get() = (bytes * 100 / OfflineModel.size).toInt()
    val action get() = when {
        active -> "Pause"
        bytes > 0 || phase == ModelPhase.Paused -> "Resume"
        else -> "Download"
    }
    val status get() = reason ?: when (phase) {
        ModelPhase.Checking -> "Checking model"
        ModelPhase.Idle -> "Download to chat offline"
        ModelPhase.Queued -> if (unmetered) "Waiting for unmetered network" else "Waiting for connection"
        ModelPhase.Downloading -> "Downloading model"
        ModelPhase.Waiting -> "Waiting for connection"
        ModelPhase.Paused -> "Paused"
        ModelPhase.Verifying -> "Verifying model"
        ModelPhase.Ready -> "Ready"
        ModelPhase.Failed -> "Download failed"
    }
}

internal object ModelDownloads {
    private const val workName = "offline-model"
    private const val notificationId = 2002
    private const val pausedNotificationId = 2003
    private val intentKey = stringPreferencesKey("transfer")
    private val revisionKey = stringPreferencesKey("revision")
    private val attemptsKey = intPreferencesKey("retries")
    private val networkKey = booleanPreferencesKey("unmetered")
    private val verifiedKey = stringPreferencesKey("verified")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val commands = Mutex()
    private val writer = Mutex()
    val engineLock = Mutex()
    private lateinit var app: Context
    private val manager by lazy { WorkManager.getInstance(app) }
    private val storage by lazy {
        PreferenceDataStoreFactory.create(produceFile = {
            File(app.noBackupFilesDir, "model.preferences_pb")
        })
    }
    val directory get() = File(app.filesDir, "offline_models")
    val installed get() = File(directory, OfflineModel.name)
    private val legacy get() = File(app.filesDir, OfflineModel.name)
    private val part get() = File(directory, OfflineModel.name + ".part")
    private val mutable = MutableStateFlow(ModelDownloadState())
    val state = mutable.asStateFlow()
    private var workId: UUID? = null

    @Synchronized
    fun initialize(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        scope.launch {
            try {
                restore()
                manager.getWorkInfosForUniqueWorkFlow(workName).collect {
                    commands.withLock {
                        val id = workId ?: return@withLock
                        val job = manager.getWorkInfoById(id).get()
                        if (mutable.value.active && (job == null || job.state.isFinished)) {
                            pauseLocked("Resume to continue")
                        } else if (mutable.value.busy && job?.state == WorkInfo.State.ENQUEUED) {
                            update(ModelPhase.Queued)
                        }
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                update(ModelPhase.Failed, "Could not access model storage")
            }
        }
    }

    private fun update(phase: ModelPhase, reason: String? = null) {
        mutable.update {
            it.copy(phase = phase, bytes = if (phase == ModelPhase.Ready) OfflineModel.size
                else part.length().coerceAtMost(OfflineModel.size), reason = reason)
        }
    }

    private fun signature(file: File): String {
        val stat = android.system.Os.stat(file.absolutePath)
        return "${OfflineModel.digest}:${file.path}:${stat.st_ino}:${stat.st_size}:${file.lastModified()}"
    }

    private suspend fun restore() {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Model directory")
        val prefs = storage.data.first()
        mutable.update { it.copy(unmetered = prefs[networkKey] == true) }
        if (prefs[revisionKey] != OfflineModel.revision || part.length() > OfflineModel.size) {
            if (part.exists() && !part.delete()) throw IOException("Partial file")
        }
        val existing = if (installed.exists()) installed else legacy
        val verified = existing.length() == OfflineModel.size &&
            (prefs[verifiedKey] == signature(existing) || OfflineModel.verify(existing))
        if (verified) {
            if (existing == legacy && !legacy.renameTo(installed)) throw IOException("Migration")
            markReady()
            return
        }
        val pending = prefs[intentKey] == "active"
        val job = manager.getWorkInfosForUniqueWork(workName).get().firstOrNull { !it.state.isFinished }
        workId = job?.id
        when {
            pending && job != null -> update(ModelPhase.Queued)
            pending || prefs[intentKey] == "paused" || part.exists() -> {
                if (job != null) manager.cancelUniqueWork(workName).result.get()
                update(ModelPhase.Paused)
            }
            else -> update(ModelPhase.Idle)
        }
    }

    private suspend fun markReady() {
        storage.edit {
            it[verifiedKey] = signature(installed)
            it.remove(intentKey)
            it.remove(attemptsKey)
        }
        update(ModelPhase.Ready)
    }

    private fun command(context: Context, block: suspend () -> Unit): Job {
        initialize(context)
        return scope.launch {
            state.first { it.phase != ModelPhase.Checking }
            commands.withLock {
                try {
                    block()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    update(ModelPhase.Failed, "Could not save download state")
                }
            }
        }
    }

    fun control(context: Context, pause: Boolean) = command(context) {
        val current = mutable.value
        if (pause && current.active) pauseLocked()
        if (!pause && !current.busy && current.phase != ModelPhase.Ready) enqueue()
    }

    fun setUnmetered(context: Context, enabled: Boolean) = command(context) {
        if (enabled == mutable.value.unmetered) return@command
        val restart = mutable.value.active
        if (restart) pauseLocked()
        storage.edit { it[networkKey] = enabled }
        mutable.update { it.copy(unmetered = enabled) }
        if (restart && mutable.value.phase == ModelPhase.Paused) enqueue()
    }

    private suspend fun enqueue() {
        val network = if (mutable.value.unmetered) NetworkType.UNMETERED else NetworkType.CONNECTED
        val work = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
            .build()
        storage.edit {
            it[intentKey] = "active"
            it[revisionKey] = OfflineModel.revision
            it[attemptsKey] = 0
        }
        update(ModelPhase.Queued)
        NotificationManagerCompat.from(app).cancel(pausedNotificationId)
        manager.enqueueUniqueWork(workName, ExistingWorkPolicy.KEEP, work).result.get()
        workId = work.id
    }

    private suspend fun pauseLocked(reason: String? = null) {
        storage.edit { it[intentKey] = "paused" }
        manager.cancelUniqueWork(workName).result.get()
        workId = null
        writer.withLock {
            if (mutable.value.phase != ModelPhase.Ready) {
                update(ModelPhase.Paused, reason)
                notifyPaused()
            }
        }
    }

    suspend fun delete(file: File, closeEngine: () -> Unit): Boolean = commands.withLock {
        if (mutable.value.busy || !writer.tryLock()) return@withLock false
        try {
            engineLock.withLock {
                if (file == installed || file == legacy) {
                    if (file == installed) closeEngine()
                    if (!file.delete()) return@withLock false
                    if (!installed.exists()) {
                        storage.edit { it.remove(verifiedKey) }
                        update(ModelPhase.Idle)
                    }
                    true
                } else file.delete()
            }
        } finally {
            writer.unlock()
        }
    }

    suspend fun run(worker: ModelDownloadWorker): ListenableWorker.Result {
        initialize(worker.applicationContext)
        state.first { it.phase != ModelPhase.Checking }
        return writer.withLock {
            try {
                if (storage.data.first()[intentKey] != "active") return@withLock ListenableWorker.Result.success()
                worker.setForeground(foreground())
                transfer(worker)
                notifyFinished(true)
                ListenableWorker.Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                val blocked = generateSequence<Throwable>(error) { it.cause }.any {
                    Build.VERSION.SDK_INT >= 31 &&
                        it is android.app.ForegroundServiceStartNotAllowedException
                }
                try {
                    storage.edit { it[intentKey] = "paused" }
                } catch (_: IOException) {
                    update(ModelPhase.Failed, "Could not save download state")
                    return@withLock ListenableWorker.Result.failure()
                }
                if (blocked) {
                    update(ModelPhase.Paused, "Open Veltrix to resume")
                    notifyPaused()
                } else {
                    update(ModelPhase.Failed, (error as? ModelError)?.message ?: "Could not save model")
                    notifyFinished(false)
                }
                ListenableWorker.Result.failure()
            }
        }
    }

    private suspend fun transfer(worker: ModelDownloadWorker) {
        val transfer = ModelTransfer(part) { bytes ->
            mutable.update { it.copy(bytes = bytes) }
            worker.setForegroundAsync(foreground())
        }
        var retries = storage.data.first()[attemptsKey] ?: 0
        while (part.length() != OfflineModel.size) {
            update(ModelPhase.Downloading)
            try {
                transfer.download()
            } catch (error: NetworkRetry) {
                currentCoroutineContext().ensureActive()
                if (retries >= 5) throw ModelError("Connection lost. Resume to retry")
                val wait = maxOf(2000L shl retries, error.delayMillis)
                retries++
                storage.edit { it[attemptsKey] = retries }
                update(ModelPhase.Waiting)
                worker.setForeground(foreground())
                delay(wait)
            }
        }
        update(ModelPhase.Verifying)
        worker.setForeground(foreground())
        if (!OfflineModel.verify(part)) {
            if (!part.delete()) throw IOException("Corrupt model")
            throw ModelError("Verification failed. Download again")
        }
        engineLock.withLock {
            currentCoroutineContext().ensureActive()
            if (!part.renameTo(installed)) throw IOException("Publication")
            markReady()
        }
    }

    private fun notification(paused: Boolean): android.app.Notification {
        val status = mutable.value
        val action = if (paused) "Resume" else "Pause"
        val intent = Intent(app, ModelDownloadReceiver::class.java).setAction(action)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val control = PendingIntent.getBroadcast(app, 0, intent, flags)
        val launch = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), flags)
        return NotificationCompat.Builder(app, NotificationChannels.OFFLINE)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Offline model · ${status.percent}%")
            .setContentText(status.status)
            .setContentIntent(launch)
            .setOnlyAlertOnce(true)
            .setOngoing(!paused)
            .setProgress(100, status.percent, status.phase == ModelPhase.Verifying)
            .apply {
                if (paused || status.active) addAction(0, action, control)
            }.build()
    }

    private fun foreground() = ForegroundInfo(
        notificationId, notification(false), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    )

    private fun notifyFinished(success: Boolean) {
        try {
            LocalNotificationHelper.showOfflineDownload(app, success)
        } catch (_: SecurityException) {
            // The transfer result is independent of notification permission.
        }
    }

    private fun notifyPaused() {
        try {
            NotificationManagerCompat.from(app).notify(pausedNotificationId, notification(true))
        } catch (_: SecurityException) {
            // Notification permission is optional for in-app controls.
        }
    }
}

class ModelDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ModelDownloads.run(this@ModelDownloadWorker)
    }
}

class ModelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        ModelDownloads.control(context, intent.action == "Pause").invokeOnCompletion { pending.finish() }
    }
}
