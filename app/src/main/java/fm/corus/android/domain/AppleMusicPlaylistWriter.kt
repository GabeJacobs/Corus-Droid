package fm.corus.android.domain

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.*
import io.ktor.http.*
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

/** Writes the entire ordered set, with bounded requests for long shows. */
internal class AppleMusicPlaylistWriter @Inject constructor(private val http: HttpClient) {
    suspend fun create(
        name: String, description: String, songIds: List<String>,
        developerToken: String, userToken: String, stillAuthorized: () -> Boolean,
    ): String {
        require(songIds.isNotEmpty())
        check(stillAuthorized())
        val response = http.post("https://api.music.apple.com/v1/me/library/playlists") {
            bearerAuth(developerToken)
            header("Music-User-Token", userToken)
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                putJsonObject("attributes") { put("name", name); put("description", description) }
            }.toString())
        }
        check(response.status == HttpStatusCode.Created) { "Apple Music playlist creation failed." }
        val data = Json.parseToJsonElement(response.body<String>()).jsonObject["data"]!!.jsonArray
        val id = data.first().jsonObject["id"]!!.jsonPrimitive.content
        require(id.matches(Regex("[A-Za-z0-9.-]+")))
        for (batch in songIds.chunked(100)) {
            check(stillAuthorized())
            val added = http.post("https://api.music.apple.com/v1/me/library/playlists/$id/tracks") {
                bearerAuth(developerToken)
                header("Music-User-Token", userToken)
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    putJsonArray("data") {
                        batch.forEach { songId -> add(buildJsonObject { put("id", songId); put("type", "songs") }) }
                    }
                }.toString())
            }
            check(added.status == HttpStatusCode.NoContent) { "Apple Music playlist tracks could not be saved." }
        }
        check(stillAuthorized())
        return id
    }

    suspend fun catalogUrl(id: String, developerToken: String, userToken: String): String? = try {
        val response = http.get("https://api.music.apple.com/v1/me/library/playlists/$id/catalog") {
            bearerAuth(developerToken)
            header("Music-User-Token", userToken)
        }
        if (!response.status.isSuccess()) null else {
            Json.parseToJsonElement(response.body<String>()).jsonObject["data"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("attributes")?.jsonObject?.get("url")?.jsonPrimitive?.content
                ?.takeIf { it.startsWith("https://music.apple.com/") }
        }
    } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
}
