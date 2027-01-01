package com.fragmentbuilds.cherryai

import kotlinx.coroutines.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal object OfflineModel {
    const val name = "Qwen2.5-1.5B-Instruct_seq128_q8_ekv4096.task"
    const val revision = "60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b"
    const val size = 1567364648L
    const val digest = "98c289e1c43cc592ac535594d5de4bdde449e8dc012ac66909064b6880f8b717"
    val url = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/$revision/$name".toHttpUrl()

    suspend fun verify(file: File): Boolean {
        if (file.length() != size) return false
        val hash = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                hash.update(buffer, 0, count)
            }
        }
        return hash.digest().joinToString("") { "%02x".format(it) } == digest
    }

    fun rangeEnd(header: String?, offset: Long): Long {
        val match = Regex("bytes (\\d+)-(\\d+)/(\\d+)").matchEntire(header.orEmpty())
        val start = match?.groupValues?.get(1)?.toLongOrNull()
        val end = match?.groupValues?.get(2)?.toLongOrNull()
        val total = match?.groupValues?.get(3)?.toLongOrNull()
        if (start != offset || end == null || end !in offset until size || total != size) {
            throw ModelError("Invalid download range")
        }
        return end
    }
}

internal class ModelError(message: String) : IOException(message)
internal class NetworkRetry(val delayMillis: Long = 0) : IOException()

internal class ModelTransfer(
    private val part: File,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .retryOnConnectionFailure(false)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
    private val progress: (Long) -> Unit
) {

    @Volatile private var activeCall: okhttp3.Call? = null

    suspend fun download() = coroutineScope {
        val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                activeCall?.cancel()
            }
        }
        try {
            var reset = false
            while (part.length() != OfflineModel.size) {
                ensureActive()
                val offset = part.length()
                if (offset > OfflineModel.size) throw ModelError("Invalid partial file size")
                checkSpace(offset)
                request(offset).use { response ->
                    if (response.code == 416) {
                        val total = response.header("Content-Range")
                        if (total != null && total != "bytes */${OfflineModel.size}") {
                            throw ModelError("Unexpected model size")
                        }
                        if (part.length() == OfflineModel.size) return@use
                        if (reset) throw ModelError("Download range rejected")
                        reset = true
                        part.outputStream().close()
                        progress(0)
                    } else {
                        copy(response, offset)
                    }
                }
            }
        } finally {
            cancellation.cancel()
        }
    }

    private fun checkSpace(offset: Long) {
        val required = OfflineModel.size - offset + 128L * 1024 * 1024
        val missing = required - part.parentFile!!.usableSpace
        if (missing > 0) throw ModelError("Free up ${(missing + 999999) / 1000000} MB to continue")
    }

    private suspend fun request(offset: Long): Response {
        var url = OfflineModel.url
        repeat(6) { hop ->
            val builder = Request.Builder().url(url).header("Accept-Encoding", "identity")
            if (offset > 0) builder.header("Range", "bytes=$offset-")
            val call = client.newCall(builder.build())
            activeCall = call
            currentCoroutineContext().ensureActive()
            val response = try {
                call.execute()
            } catch (error: IOException) {
                throw NetworkRetry()
            }
            if (response.code in listOf(301, 302, 303, 307, 308)) {
                response.use {
                    if (hop == 0 && (it.header("X-Repo-Commit") != OfflineModel.revision ||
                            it.header("X-Linked-Size") != OfflineModel.size.toString() ||
                            it.header("X-Linked-ETag")?.trim('"') != OfflineModel.digest)
                    ) throw ModelError("Unexpected model revision")
                    url = it.header("Location")?.let(url::resolve)?.takeIf { target -> target.isHttps }
                        ?: throw ModelError("Invalid download redirect")
                }
            } else {
                if (hop > 0 && response.code in listOf(200, 206, 416)) return response
                response.close()
                if (response.code == 408 || response.code == 429 || response.code in 500..599 ||
                    (hop > 0 && response.code in listOf(401, 403))
                ) {
                    val retry = response.header("Retry-After")
                    val seconds = retry?.toLongOrNull()
                    val delay = if (seconds != null) TimeUnit.SECONDS.toMillis(seconds) else {
                        runCatching {
                            java.time.ZonedDateTime.parse(retry, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
                                .toInstant().toEpochMilli() - System.currentTimeMillis()
                        }.getOrDefault(0L)
                    }
                    throw NetworkRetry(delay)
                }
                throw ModelError("Download rejected (HTTP ${response.code})")
            }
        }
        throw ModelError("Too many download redirects")
    }

    private suspend fun copy(response: Response, offset: Long) {
        val start = if (response.code == 200) 0L else offset
        val end = if (response.code == 200) OfflineModel.size - 1
            else OfflineModel.rangeEnd(response.header("Content-Range"), start)
        val body = response.body ?: throw NetworkRetry()
        val length = body.contentLength()
        if (length >= 0 && length != end - start + 1) throw ModelError("Unexpected download length")
        if (start != offset) checkSpace(0)
        val input = body.byteStream()
        var position = start
        var lastUpdate = 0L
        java.io.FileOutputStream(part, start != 0L).use { output ->
            val buffer = ByteArray(128 * 1024)
            while (position <= end) {
                currentCoroutineContext().ensureActive()
                val count = try {
                    input.read(buffer, 0, minOf(buffer.size.toLong(), end - position + 1).toInt())
                } catch (error: IOException) {
                    throw NetworkRetry()
                }
                if (count < 0) throw NetworkRetry()
                output.write(buffer, 0, count)
                position += count
                val now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())
                if (now - lastUpdate >= 500 || position > end) {
                    progress(position)
                    lastUpdate = now
                }
            }
        }
    }
}
