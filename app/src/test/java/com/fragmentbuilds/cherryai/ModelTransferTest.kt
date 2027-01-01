package com.fragmentbuilds.cherryai

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.Protocol
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelTransferTest {
    @get:Rule val folder = TemporaryFolder()

    private val requests = mutableListOf<Request>()

    private fun transfer(code: Int, range: String?, bytes: String): ModelTransfer {
        val part = folder.newFile()
        part.writeText("abc")
        val client = OkHttpClient.Builder().followRedirects(false).addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            val response = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("test")
            if (request.url == OfflineModel.url) {
                response.code(302)
                    .header("Location", "https://cdn.example/model")
                    .header("X-Linked-ETag", OfflineModel.digest)
                    .header("X-Linked-Size", OfflineModel.size.toString())
                    .header("X-Repo-Commit", OfflineModel.revision)
                    .body("".toResponseBody())
            } else {
                response.code(code).body(bytes.toResponseBody())
                if (range != null) response.header("Content-Range", range)
            }
            response.build()
        }.build()
        return ModelTransfer(part, client) {}
    }

    private fun saved() = folder.root.listFiles()!!.single().readText()

    @Test fun preservesRangeAcrossRedirectAndResolvesAgain() {
        val transfer = transfer(206, "bytes 3-5/${OfflineModel.size}", "def")
        assertThrows(ModelError::class.java) { runBlocking { transfer.download() } }
        assertEquals("abcdef", saved())
        assertEquals(listOf("bytes=3-", "bytes=3-", "bytes=6-", "bytes=6-"), requests.map { it.header("Range") })
        assertEquals(OfflineModel.url, requests[2].url)
    }

    @Test fun rejectsWrongOffsetBeforeWriting() {
        val transfer = transfer(206, "bytes 2-4/${OfflineModel.size}", "xyz")
        assertThrows(ModelError::class.java) { runBlocking { transfer.download() } }
        assertEquals("abc", saved())
    }

    @Test fun rejectsShortFullResponseBeforeTruncating() {
        val transfer = transfer(200, null, "xyz")
        assertThrows(ModelError::class.java) { runBlocking { transfer.download() } }
        assertEquals("abc", saved())
    }

    @Test fun resetsRejectedRangeOnlyOnce() {
        val transfer = transfer(416, "bytes */${OfflineModel.size}", "")
        assertThrows(ModelError::class.java) { runBlocking { transfer.download() } }
        assertEquals("", saved())
        assertEquals(4, requests.size)
        assertNull(requests.last().header("Range"))
    }

    @Test fun transientFailureKeepsBytes() {
        val transfer = transfer(503, null, "")
        assertThrows(NetworkRetry::class.java) { runBlocking { transfer.download() } }
        assertEquals("abc", saved())
    }
}
