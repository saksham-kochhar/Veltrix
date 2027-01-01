package com.fragmentbuilds.cherryai

import android.content.ContentValues
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object GeneratedImageStore {
    private const val MAX_DOWNLOAD = 32L * 1024 * 1024

    fun download(context: Context, job: ImageJob, link: String): ChatAttachment {
        val url = URL(link)
        require(url.protocol == "https" && url.host.endsWith(".backblazeb2.com"))
        val directory = File(context.filesDir, "media").apply { mkdirs() }
        val target = File(directory, UUID.fromString(job.requestId).toString())
        val temporary = File.createTempFile("image-", ".part", directory)
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 20_000
            connection.readTimeout = 45_000
            check(connection.responseCode == 200)
            connection.inputStream.use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var size = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        size += read
                        require(size <= MAX_DOWNLOAD)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.path, info)
            val mime = info.outMimeType
            require(mime == "image/png" || mime == "image/jpeg" || mime == "image/webp")
            require(info.outWidth in 1..8192 && info.outHeight in 1..8192)
            require(job.action != "remove_background" || mime == "image/png")
            check(temporary.renameTo(target))
            val extension = mime.substringAfter('/')
            return ChatAttachment(target.name, "image", "Veltrix-${target.name}.$extension", mime, target.length())
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    fun save(context: Context, file: ChatAttachment) {
        val source = ChatAttachmentStore.file(context, file) ?: error("Image unavailable")
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, file.mimeType)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Couldn't create gallery image")
        try {
            val stream = resolver.openOutputStream(uri) ?: error("Couldn't open gallery image")
            stream.use { output -> source.inputStream().use { it.copyTo(output) } }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            check(resolver.update(uri, values, null, null) == 1)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    suspend fun copyToClipboard(context: Context, file: ChatAttachment) {
        val uri = withContext(Dispatchers.IO) {
            val source = ChatAttachmentStore.file(context, file) ?: error("Image unavailable")
            // The original file has no extension. Android needs one to resolve the image MIME type.
            val directory = File(context.cacheDir, "clipboard").apply { mkdirs() }
            val extension = when (file.mimeType) {
                "image/jpeg" -> "jpg"
                "image/webp" -> "webp"
                "image/png" -> "png"
                else -> error("Unsupported image type")
            }
            val copy = File(directory, "${source.name}.$extension")
            if (!copy.exists() || copy.length() != source.length()) source.copyTo(copy, overwrite = true)
            directory.listFiles()?.filter { it != copy }?.forEach { it.delete() }
            FileProvider.getUriForFile(context, "${context.packageName}.media", copy)
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newUri(context.contentResolver, file.name, uri))
    }

    fun share(context: Context, file: ChatAttachment) {
        val source = ChatAttachmentStore.file(context, file) ?: error("Image unavailable")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.media", source)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share image"))
    }

    fun reportCopy(context: Context, file: ChatAttachment): ByteArray {
        val bitmap = ChatAttachmentStore.thumbnail(context, file, 1024) ?: error("Image unavailable")
        try {
            val scale = minOf(1f, 1024f / maxOf(bitmap.width, bitmap.height))
            val resized = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1), true)
            try {
                val output = ByteArrayOutputStream()
                for (quality in 85 downTo 15 step 10) {
                    output.reset()
                    check(resized.compress(Bitmap.CompressFormat.JPEG, quality, output))
                    if (output.size() <= 500 * 1024) return output.toByteArray()
                }
                error("Couldn't prepare report image")
            } finally {
                if (resized !== bitmap) resized.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }
}
