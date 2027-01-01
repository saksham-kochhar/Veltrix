package com.fragmentbuilds.cherryai

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fragmentbuilds.cherryai.chathistorry.ChatHistoryStore
import com.fragmentbuilds.cherryai.chathistorry.ChatSession
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ImageStorageTest {
    private val context = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
        private val root = File(baseContext.cacheDir, UUID.randomUUID().toString()).apply { mkdirs() }
        override fun getFilesDir(): File = root
    }

    @Test
    fun pendingImageSurvivesRestartWithoutSyncingPromptOrInputs() {
        val uid = UUID.randomUUID().toString()
        val job = ImageJob(UUID.randomUUID().toString(), "edit", "make it blue", "model", "1:1",
            listOf(ChatAttachment("input", "image", "photo.png", "image/png", 100)))
        val session = ChatSession(id = uid, messages = listOf(Response("Preparing", "Model", imageJob = job)))
        try {
            ChatHistoryStore.upsertLocal(context, uid, session)
            val restored = ChatHistoryStore.findLocal(context, uid, uid)
            assertEquals(job, restored?.messages?.single()?.imageJob)
            val remote = ChatHistoryStore.sessionToMap(session).toString()
            assertFalse(remote.contains(job.prompt))
            assertFalse(remote.contains("photo.png"))
        } finally {
            File(context.filesDir, "chat_history_$uid.json").delete()
        }
    }

    @Test
    fun mediaSurvivesChatEvictionAndIsScopedToTheAccount() {
        val uid = UUID.randomUUID().toString()
        val other = UUID.randomUUID().toString()
        val media = File(context.filesDir, "media").apply { mkdirs() }
        val uploaded = ChatAttachment(UUID.randomUUID().toString(), "image", "photo.jpg", "image/jpeg", 1)
        val generated = ChatAttachment(UUID.randomUUID().toString(), "image", "result.png", "image/png", 1)
        val document = ChatAttachment(UUID.randomUUID().toString(), "pdf", "doc.pdf", "application/pdf", 1)
        val job = ImageJob(generated.id, "edit", "make it blue", "model", "1:1", emptyList(), pending = false)
        try {
            listOf(uploaded, generated, document).forEach { File(media, it.id).writeBytes(byteArrayOf(1)) }
            val chat = ChatSession(id = "first", updatedAt = 1, messages = listOf(
                Response("Review", "User", attachments = listOf(uploaded, document)),
                Response("Image ready", "Model", attachments = listOf(generated), imageJob = job)
            ))
            repeat(2) { ChatHistoryStore.upsertLocal(context, uid, chat) }
            repeat(5) { index ->
                ChatHistoryStore.upsertLocal(context, uid, ChatSession(id = "chat$index", updatedAt = index + 2L))
            }
            assertNull(ChatHistoryStore.findLocal(context, uid, "first"))
            val images = MediaLibrary.load(context, uid)
            assertEquals(2, images.size)
            assertEquals(setOf(uploaded, generated), images.map { it.file }.toSet())
            assertEquals(job, images.single { it.file == generated }.job)
            assertTrue(MediaLibrary.load(context, other).isEmpty())
            MediaLibrary.deleteAccount(context, uid)
            assertFalse(ChatAttachmentStore.exists(context, uploaded))
            assertFalse(ChatAttachmentStore.exists(context, generated))
            assertFalse(ChatAttachmentStore.exists(context, document))
        } finally {
            File(context.filesDir, "chat_history_$uid.json").delete()
            listOf(uploaded, generated, document).forEach { ChatAttachmentStore.remove(context, it) }
        }
    }

    @Test
    fun pngEditPreservesTransparencyAndReportIsBounded() {
        val id = UUID.randomUUID().toString()
        val file = File(File(context.filesDir, "media").apply { mkdirs() }, id)
        val bitmap = Bitmap.createBitmap(2048, 1024, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val original = ChatAttachment(id, "image", "result.png", "image/png", file.length())
        try {
            val edited = ChatAttachmentStore.editCopy(context, original)
            try {
                val copy = BitmapFactory.decodeFile(ChatAttachmentStore.file(context, edited)!!.path)
                assertEquals(1536, copy.width)
                assertEquals(0, Color.alpha(copy.getPixel(0, 0)))
                copy.recycle()
                val report = GeneratedImageStore.reportCopy(context, original)
                assertTrue(report.size <= 500 * 1024)
                val info = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(report, 0, report.size, info)
                assertEquals("image/jpeg", info.outMimeType)
                assertTrue(info.outWidth <= 1024)
            } finally {
                ChatAttachmentStore.remove(context, edited)
            }
        } finally {
            file.delete()
        }
    }
}
