package com.fragmentbuilds.cherryai

import com.fragmentbuilds.cherryai.chathistorry.priorTurns
import org.junit.Assert.assertEquals
import org.junit.Test

class PriorTurnsTest {

    private val earlier = listOf(Response("hi", "User"), Response("hello", "Model"))

    @Test
    fun excludesCurrentQuestionAndItsReplyPlaceholder() {
        val messages = earlier + Response("now", "User") + Response("", "Model")

        assertEquals(earlier, priorTurns(messages))
    }

    @Test
    fun firstMessageHasNoPriorTurns() {
        val messages = listOf(Response("now", "User"), Response("", "Model"))

        assertEquals(emptyList<Response>(), priorTurns(messages))
    }
}
