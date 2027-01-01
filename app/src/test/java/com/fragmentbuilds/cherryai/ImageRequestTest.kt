package com.fragmentbuilds.cherryai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageRequestTest {
    private val photo = ChatAttachment("photo", "image", "photo.jpg", "image/jpeg", 100)

    @Test
    fun directRequestsGenerateImages() {
        listOf(
            "Generate an image of a cow sitting on the sun",
            "can you generate a image of a dog on a cow?",
            "Could you please create a realistic picture of a river?",
            "Draw a cow sitting on the sun",
            "I want you to make me a logo for a bakery",
            "Please generate\nan image of a mountain"
        ).forEach { assertEquals(it, "generate", imageRequestAction(it, emptyList())) }
    }

    @Test
    fun questionsAndRequestsForTextStayInChat() {
        listOf(
            "How do I generate an image?",
            "Explain how to draw a cow",
            "Write a prompt to create an image",
            "Generate an image prompt for a cow",
            "Create an image generator in Kotlin",
            "Draw a conclusion from these results",
            "Can you describe this picture?"
        ).forEach { assertNull(it, imageRequestAction(it, emptyList())) }
    }

    @Test
    fun attachedImagesCanBeEditedWhileDocumentsStayInChat() {
        assertEquals("edit", imageRequestAction("Edit this photo to add a hat", listOf(photo)))
        assertEquals("edit", imageRequestAction("Create a painting of this", listOf(photo)))
        assertEquals("remove_background", imageRequestAction("Remove the background", listOf(photo)))
        assertNull(imageRequestAction("Describe this photo", listOf(photo)))
        assertNull(imageRequestAction("Generate an image", listOf(photo.copy(type = "pdf"))))
    }
}
