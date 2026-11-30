package fm.corus.android.data.remote

import com.google.android.gms.tasks.Tasks
import com.google.firebase.functions.*
import fm.corus.android.domain.QueuedTrack
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.*

class AppleMusicStorefrontPlaybackTest {
    @Test fun `full song playback requests listener storefront and uses repaired Dove ID`() = runTest {
        val functions = mock<FirebaseFunctions>()
        val callable = mock<HttpsCallableReference>()
        whenever(functions.getHttpsCallable("appleMusicLookup")).thenReturn(callable)
        val result = mock<HttpsCallableResult> { on { getData() } doReturn mapOf("appleMusicId" to "1783165451") }
        whenever(callable.call(any())).thenReturn(Tasks.forResult(result))
        val source = CloudFunctionsDataSource(functions, mock(), mock())
        val track = QueuedTrack(trackId = "4xnyBIfiVgT7ZjrHGdrHtw", trackName = "Dove", artistName = "Cymande",
            albumArtURL = null, previewUrl = null, spotifyURI = null, spotifyWebURL = null,
            isrc = "GB8A91200030", sourcePostId = null, appleMusicId = "1600390405", durationMs = 655440)
        assertEquals("1783165451", source.resolveAppleMusicSong(track, "us"))
        val params = argumentCaptor<Map<String, Any>>()
        verify(callable).call(params.capture())
        assertEquals(true, params.firstValue["requireStorefrontMatch"])
        assertEquals("us", params.firstValue["storefront"])
        assertEquals("GB8A91200030", params.firstValue["isrc"])
        assertEquals("1600390405", params.firstValue["appleMusicId"])
    }
}
