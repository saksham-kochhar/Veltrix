package com.fragmentbuilds.cherryai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttachmentHistoryTest {
    private val file = ChatAttachment("a", "image", "photo.jpg", "image/jpeg", 6L * 1024 * 1024)
    private val first = Response("Look", "User", attachments = listOf(file))
    private val text = Response("Follow up", "User")

    @Test fun twoTextTurnsExpireAnImage() {
        val turns = listOf(first, Response("ok", "Model"), text)
        assertEquals(listOf(file), attachmentHistory(turns, 0, emptyList()) { true }.first().attachments)
        assertTrue(attachmentHistory(turns + text, 0, emptyList()) { true }.first().attachments.isEmpty())
    }

    @Test fun newestFilesTakePriorityAndSkippedFilesAreNamed() {
        val next = file.copy(id = "b", name = "next.jpg")
        val history = attachmentHistory(listOf(first), 0, listOf(next)) { true }
        assertTrue(history.single().attachments.isEmpty())
        assertTrue(history.single().message.contains("photo.jpg"))
    }

    @Test fun missingFileDoesNotPreventNewChat() {
        val history = attachmentHistory(listOf(first), 0, emptyList()) { false }
        assertTrue(history.single().attachments.isEmpty())
        assertTrue(history.single().message.contains("not on this device"))
    }

    @Test fun generatedImagesAreNeverSentWithChat() {
        val generated = Response("Image ready", "Model", attachments = listOf(file))
        val history = attachmentHistory(listOf(generated, text), 0, emptyList()) { true }
        assertTrue(history.all { it.attachments.isEmpty() })
    }

    @Test fun compactedRecentFilesRemainAvailable() {
        val history = attachmentHistory(listOf(first, text), 2, emptyList()) { true }
        assertEquals(listOf(file), history.first().attachments)
    }
}
