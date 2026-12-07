package fm.corus.android.service

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RemoteConfigServiceLiveTrackProgressTest {
    @Test
    fun `progress defaults off and follows activated remote changes`() {
        val key = "live_track_progress_enabled"
        val preferences = mock<SharedPreferences> {
            on { getBoolean(any(), any()) } doAnswer { it.getArgument<Boolean>(1) }
        }
        val context = mock<Context> {
            on { getSharedPreferences(any(), any()) } doReturn preferences
        }
        val defaultOff = configValue(FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT, false)
        val remoteOn = configValue(FirebaseRemoteConfig.VALUE_SOURCE_REMOTE, true)
        val remoteOff = configValue(FirebaseRemoteConfig.VALUE_SOURCE_REMOTE, false)
        val remoteConfig = mock<FirebaseRemoteConfig> {
            on { getValue(key) } doReturn defaultOff
        }
        val service = RemoteConfigService(remoteConfig, mock<FirebaseAuth>(), context)

        val defaults = argumentCaptor<Map<String, Any>>()
        verify(remoteConfig).setDefaultsAsync(defaults.capture())
        assertEquals(false, defaults.firstValue[key])
        assertFalse(service.liveTrackProgressEnabled)

        whenever(remoteConfig.getValue(key)).thenReturn(remoteOn)
        assertTrue(service.liveTrackProgressEnabled)
        whenever(remoteConfig.getValue(key)).thenReturn(remoteOff)
        assertFalse(service.liveTrackProgressEnabled)
    }

    private fun configValue(valueSource: Int, enabled: Boolean): FirebaseRemoteConfigValue =
        mock {
            on { source } doReturn valueSource
            on { asBoolean() } doReturn enabled
        }
}
