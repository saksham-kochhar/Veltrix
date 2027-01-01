package com.fragmentbuilds.cherryai

import com.fragmentbuilds.cherryai.chathistorry.ChatHistoryStore
import com.fragmentbuilds.cherryai.chathistorry.ChatSession
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageChatHistoryTest {
    private val file = ChatAttachment("f", "image", "a.jpg", "image/jpeg", 10)
    private val job = ImageJob("r1", "generate", "a secret prompt", "model-a", "1:1", emptyList())
    private val waiting = Response("Preparing image…", "Model", imageJob = job)
    private val done = Response("Image ready", "Model", attachments = listOf(file),
        imageJob = job.copy(pending = false))

    @Test fun cloudChatKeepsWhatReportingNeeds() {
        val map = ChatHistoryStore.sessionToMap(ChatSession(id = "s", messages = listOf(done)))
        val restored = ChatHistoryStore.sessionFromMap(map).messages.single().imageJob!!
        assertEquals(listOf("r1", "generate", "model-a", "1:1"),
            listOf(restored.requestId, restored.action, restored.model, restored.aspectRatio))
        assertEquals("", restored.prompt)  // the prompt stays on the phone
        assertEquals(false, restored.pending)
    }

    @Test fun staleSaveCannotReplaceAFinishedImage() {
        val saved = ChatSession(id = "s", messages = listOf(done))
        val stale = ChatSession(id = "s", messages = listOf(waiting, Response("hello", "User")))
        val merged = ChatHistoryStore.keepImageResults(saved, stale).messages
        assertEquals(listOf(done, Response("hello", "User")), merged)
    }

    @Test fun newResultStillReplacesTheWaitingMessage() {
        val saved = ChatSession(id = "s", messages = listOf(waiting))
        val fresh = ChatSession(id = "s", messages = listOf(done))
        assertEquals(listOf(done), ChatHistoryStore.keepImageResults(saved, fresh).messages)
    }
}
