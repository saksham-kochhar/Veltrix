package com.fragmentbuilds.cherryai

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID

object ChatAttachmentStore {
    const val MAX_FILES = 4
    const val MAX_TOTAL_BYTES = 10L * 1024 * 1024
    private const val STORAGE_LIMIT = 200L * 1024 * 1024

    fun import(context: Context, uri: Uri, remaining: Long): ChatAttachment {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: throw IllegalArgumentException("Unknown file type")
        val type = when {
            mime in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/heic", "image/heif", "image/avif") -> "image"
            mime == "application/pdf" -> "pdf"
            else -> throw IllegalArgumentException("Choose an image or PDF")
        }
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.take(120) ?: "attachment"
        val directory = File(context.filesDir, if (type == "image") "media" else "media/documents").apply { mkdirs() }
        val id = UUID.randomUUID().toString()
        val destination = File(directory, id)
        try {
            if (type == "image") {
                val source = ImageDecoder.createSource(resolver, uri)
                encodeImage(source, destination, Bitmap.CompressFormat.JPEG)
            } else {
                val input = resolver.openInputStream(uri) ?: error("Couldn't read this PDF")
                input.use {
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= remaining) { "Attachments must total 10 MB or less" }
                            output.write(buffer, 0, count)
                        }
                    }
                }
                ParcelFileDescriptor.open(destination, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { pdf ->
                        require(pdf.pageCount in 1..20) { "PDFs must contain 1 to 20 pages" }
                    }
                }
            }
            val size = destination.length()
            require(size in 1..remaining) { "Attachments must total 10 MB or less" }
            if (type == "pdf") trimOldFiles(directory, destination)
            return ChatAttachment(id, type, name, if (type == "image") "image/jpeg" else mime, size)
        } catch (error: Exception) {
            destination.delete()
            throw error
        }
    }

    private fun encodeImage(source: ImageDecoder.Source, destination: File, format: Bitmap.CompressFormat) {
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            val scale = minOf(1.0, 1536.0 / maxOf(width, height))
            decoder.setTargetSize(
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1)
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        try {
            destination.outputStream().use { output ->
                require(bitmap.compress(format, 88, output)) {
                    "Couldn't prepare this image"
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun editCopy(context: Context, original: ChatAttachment): ChatAttachment {
        val source = file(context, original) ?: error("Image is not on this device")
        val target = File(source.parentFile, UUID.randomUUID().toString())
        val format = if (original.mimeType == "image/png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        try {
            encodeImage(ImageDecoder.createSource(source), target, format)
            require(target.length() in 1..MAX_TOTAL_BYTES) { "Image exceeds 10 MB" }
            return original.copy(id = target.name, size = target.length())
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    internal fun file(context: Context, attachment: ChatAttachment): File? {
        val id = attachment.id
        if (!id.matches(Regex("[a-zA-Z0-9_-]{1,128}"))) return null
        val directory = File(context.filesDir, "media")
        return File(directory, id).takeIf { it.isFile }
            ?: File(directory, "documents/$id").takeIf { it.isFile }
    }

    fun thumbnail(context: Context, attachment: ChatAttachment, maxEdge: Int = 128): Bitmap? {
        val source = file(context, attachment) ?: return null
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            val sample = (maxOf(info.size.width, info.size.height) / maxEdge).coerceAtLeast(1)
            decoder.setTargetSampleSize(sample)
        }
    }

    fun payload(context: Context, attachments: List<ChatAttachment>): org.json.JSONArray {
        val array = org.json.JSONArray()
        attachments.forEach { file ->
            val bytes = bytes(context, file) ?: error("${file.name} is not on this device")
            val encoded = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            array.put(org.json.JSONObject().put("id", file.id).put("type", file.type)
                .put("name", file.name).put("mime_type", file.mimeType).put("data", encoded))
        }
        return array
    }

    fun bytes(context: Context, attachment: ChatAttachment): ByteArray? =
        file(context, attachment)?.readBytes()

    fun exists(context: Context, attachment: ChatAttachment): Boolean =
        file(context, attachment) != null

    fun remove(context: Context, attachment: ChatAttachment) {
        file(context, attachment)?.delete()
    }

    fun deleteAll(context: Context, uid: String) {
        MediaLibrary.deleteAccount(context, uid)
        File(context.cacheDir, "clipboard").deleteRecursively()
    }

    private fun trimOldFiles(directory: File, newest: File) {
        val files = directory.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }.orEmpty()
        var size = files.sumOf { it.length() }
        for (file in files) {
            if (size <= STORAGE_LIMIT) break
            if (file != newest) {
                size -= file.length()
                file.delete()
            }
        }
    }
}
