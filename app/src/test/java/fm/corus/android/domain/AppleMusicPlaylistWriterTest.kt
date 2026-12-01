package fm.corus.android.domain

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AppleMusicPlaylistWriterTest {
    @Test fun longShowWritesEverySongInOrderAcrossBatches() = runTest {
        val written = mutableListOf<String>()
        val sizes = mutableListOf<Int>()
        val client = HttpClient(MockEngine { request ->
            assertEquals("Bearer developer", request.headers[HttpHeaders.Authorization])
            assertEquals("listener", request.headers["Music-User-Token"])
            if (request.url.encodedPath.endsWith("/tracks")) {
                val rows = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject["data"]!!.jsonArray
                sizes.add(rows.size)
                written.addAll(rows.map { it.jsonObject["id"]!!.jsonPrimitive.content })
                respond("", HttpStatusCode.NoContent)
            } else {
                assertEquals("Full show", Json.parseToJsonElement(request.body.toByteArray().decodeToString())
                    .jsonObject["attributes"]!!.jsonObject["name"]!!.jsonPrimitive.content)
                respond("""{"data":[{"id":"p.full-show"}]}""", HttpStatusCode.Created)
            }
        })
        try {
            val songs = (1..245).map { "$it" }
            val id = AppleMusicPlaylistWriter(client).create("Full show", "Corus", songs, "developer", "listener") { true }
            assertEquals("p.full-show", id)
            assertEquals(listOf(100, 100, 45), sizes)
            assertEquals(songs, written)
        } finally { client.close() }
    }

    @Test fun failedBatchDoesNotReportACompleteExport() = runTest {
        var calls = 0
        val client = HttpClient(MockEngine {
            calls++
            when(calls) {
                1 -> respond("""{"data":[{"id":"p.show"}]}""", HttpStatusCode.Created)
                2 -> respond("", HttpStatusCode.NoContent)
                else -> respond("", HttpStatusCode.Forbidden)
            }
        })
        try {
            val result = runCatching { AppleMusicPlaylistWriter(client).create("Show", "Corus", (1..245).map { "$it" }, "dev", "user") { true } }
            assertTrue(result.isFailure)
            assertEquals(3, calls)
        } finally { client.close() }
    }

    @Test fun accountChangeStopsFurtherBatches() = runTest {
        var authorized = true
        var calls = 0
        val client = HttpClient(MockEngine {
            calls++
            if(calls == 1) respond("""{"data":[{"id":"p.show"}]}""", HttpStatusCode.Created)
            else { authorized = false; respond("", HttpStatusCode.NoContent) }
        })
        try {
            val result = runCatching { AppleMusicPlaylistWriter(client).create("Show", "Corus", (1..245).map { "$it" }, "dev", "user") { authorized } }
            assertTrue(result.isFailure)
            assertEquals(2, calls)
        } finally { client.close() }
    }
}
