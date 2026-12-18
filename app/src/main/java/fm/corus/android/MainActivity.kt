package fm.corus.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import fm.corus.android.age.startWithAgeGate
import fm.corus.android.service.RemoteConfigService
import androidx.activity.ComponentActivity
import fm.corus.android.i18n.LanguageManager
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.AndroidEntryPoint
import fm.corus.android.data.repository.SubscriptionRepository
import fm.corus.android.domain.SpotifyConnectContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import fm.corus.android.domain.SpotifyLibraryAuthService
import fm.corus.android.domain.SpotifyPlaybackService
import fm.corus.android.domain.NowPlayingManager
import fm.corus.android.service.AnalyticsService
import fm.corus.android.service.CorusFirebaseMessagingService
import fm.corus.android.service.DeepLinkDestination
import fm.corus.android.service.DeepLinkHandler
import fm.corus.android.ui.CorusApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var mapDeviceCityRefresh: fm.corus.android.ui.screens.map.MapDeviceCityRefresh
    @Inject lateinit var subscriptionRepository: SubscriptionRepository
    @Inject lateinit var analyticsService: AnalyticsService
    @Inject lateinit var followingActivityDataSource: fm.corus.android.data.remote.FirestoreDataSource
    @Inject lateinit var spotifyPlaybackService: SpotifyPlaybackService
    @Inject lateinit var appleMusicPlayback: fm.corus.android.domain.AppleMusicPlayback
    @Inject lateinit var nowPlayingManager: NowPlayingManager
    @Inject lateinit var audiomackAuthService: fm.corus.android.domain.AudiomackAuthService
    @Inject lateinit var youtubeMusicService: fm.corus.android.domain.YouTubeMusicService
    @Inject lateinit var spotifyLibraryAuthService: SpotifyLibraryAuthService

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.wrapContext(newBase))
    }

    private val _pendingNotificationDestination = MutableStateFlow<DeepLinkDestination?>(null)
    val pendingNotificationDestination: StateFlow<DeepLinkDestination?> = _pendingNotificationDestination.asStateFlow()

    @Inject lateinit var remoteConfigService: RemoteConfigService
    private var startedCorus = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Activity result launchers must register before the asynchronous Play check.
        youtubeMusicService.attach(this)
        startWithAgeGate(remoteConfigService, analyticsService, savedInstanceState == null, splash, ::startCorus)
    }

    private fun startCorus(needsBirthday: Boolean) {
        startedCorus = true
        fm.corus.android.service.GroupInvite.restore(this)
        fm.corus.android.service.ReferralAttribution.collectLauncher(this)
        intent.data?.let {
            if (fm.corus.android.service.GroupInvite.capture(this, it)) intent.data = null
            else fm.corus.android.service.ReferralService.capture(this, it.toString())
        }
        fm.corus.android.service.ReferralAttribution.handle(intent)
        fm.corus.android.service.ReferralService.readInstallReferrer(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                fm.corus.android.service.ReferralService.enabled.collectLatest { enabled ->
                    if (enabled) {
                        fm.corus.android.service.ReferralService.readInstallReferrer(this@MainActivity)
                        fm.corus.android.service.ReferralService.session(this@MainActivity)
                        if (fm.corus.android.service.ReferralService.welcome.value != null) subscriptionRepository.checkStatus()
                    }
                }
            }
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resumeCorus()
        handleAudiomackAuthRedirect(intent)
        handleSpotifyAuthRedirect(intent)
        handleNotificationIntent(intent)
        handleWebLinkIntent(intent)
        enableEdgeToEdge()

        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && FirebaseAuth.getInstance().currentUser != null) {
                lifecycleScope.launch { mapDeviceCityRefresh.refresh() }
                lifecycleScope.launch {
                    subscriptionRepository.checkStatus()
                    // Catches the time-rolloff case: user posted N times, left
                    // the app open overnight, comes back after the oldest post
                    // aged out. Skipped for paid/verified users and throttled
                    // to one call per POST_LIMIT_REFRESH_THROTTLE_MS.
                    subscriptionRepository.refreshPostLimitIfNeeded()
                }
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    followingActivityDataSource.recordFollowingActivitySession()
                    fm.corus.android.service.ReferralService.session(this@MainActivity)
                    if (fm.corus.android.service.ReferralService.welcome.value != null) subscriptionRepository.checkStatus()
                    delay(300_000)
                }
            }
        }

        setContent {
            CorusApp(
                needsBirthday = needsBirthday,
                deepLinkIntent = intent,
                pendingNotificationDestination = pendingNotificationDestination,
                onNotificationDestinationConsumed = { _pendingNotificationDestination.value = null },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (startedCorus) resumeCorus()
    }

    private fun resumeCorus() {
        lifecycleScope.launch { youtubeMusicService.flush() }
        fm.corus.android.domain.SpotifyConnectContext.setActivity(this)
    }

    override fun onPause() {
        fm.corus.android.domain.SpotifyConnectContext.setActivity(null)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        nowPlayingManager.setCorusWindowFocused(hasFocus)
    }

    override fun onDestroy() {
        youtubeMusicService.detach()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!startedCorus) return
        intent.data?.let {
            if (fm.corus.android.service.GroupInvite.capture(this, it)) intent.data = null
            else fm.corus.android.service.ReferralService.capture(this, it.toString())
        }
        fm.corus.android.service.ReferralAttribution.handle(intent)
        handleAudiomackAuthRedirect(intent)
        handleSpotifyAuthRedirect(intent)
        handleNotificationIntent(intent)
        handleWebLinkIntent(intent)
    }

    @Deprecated("Required for Spotify auth-lib AuthorizationClient")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            SpotifyConnectContext.AUTH_REQUEST_CODE -> SpotifyConnectContext.deliverAuthorizationResult(resultCode, data)
            fm.corus.android.domain.AppleMusicPlayback.AUTH_REQUEST_CODE -> appleMusicPlayback.deliverAuthorizationResult(data)
        }
    }

    private fun handleAudiomackAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if(uri.scheme != "corus" || uri.host != "audiomack-auth") return
        intent.data = null
        lifecycleScope.launch { try { audiomackAuthService.finish(uri) } catch(e: Exception) { if(e is kotlinx.coroutines.CancellationException) throw e; fm.corus.android.ui.components.ToastManager.show(e.message ?: "Couldn’t connect Audiomack.") } }
    }

    private fun handleSpotifyAuthRedirect(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == BuildConfig.CORUS_URL_SCHEME && uri.host == "spotify-auth") {
            // Both the App Remote playback flow and the library-save Web API
            // flow share this same redirect URI (one registered Spotify
            // Developer app). The library-save flow is a `code` exchange
            // (Authorization Code + PKCE); App Remote returns an `access_token`
            // (or `error`) directly. Route by presence of `code` FIRST so the
            // two flows never cross — SpotifyPlaybackService.handleRedirectUri
            // is untouched otherwise.
            if (uri.getQueryParameter("code") != null) {
                lifecycleScope.launch { spotifyLibraryAuthService.handleRedirect(uri) }
            } else {
                spotifyPlaybackService.handleRedirectUri(uri)
            }
            intent.data = null
        }
    }

    /**
     * Handle an App Link / custom-scheme VIEW intent (e.g. the verified
     * https://app.corus.fm/settings/club App Link, or corus://…). Parses the
     * launch Uri into a [DeepLinkDestination] and routes it through the same
     * pendingNotificationDestination channel [handleNotificationIntent] uses, so
     * MainTabScreen navigates once it's composed. A notification intent doesn't
     * also carry a VIEW Uri, so this never fights [handleNotificationIntent];
     * the ACTION_VIEW guard keeps us from touching launcher/notification intents.
     */
    private fun handleWebLinkIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val destination = DeepLinkHandler.parse(intent) ?: return
        analyticsService.logDeepLinkOpened(destination.analyticsType())
        _pendingNotificationDestination.value = destination
        // Clear the data so a config-change relaunch doesn't re-navigate.
        intent.data = null
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val extras = intent?.extras ?: return

        // Case 1: Foreground — our CorusFirebaseMessagingService built the notification
        // with a from_notification flag and notif_-prefixed data keys.
        val fromCustomNotification = extras.getBoolean(CorusFirebaseMessagingService.EXTRA_FROM_NOTIFICATION, false)

        // Case 2: Background — FCM auto-displayed the notification; the raw data
        // payload arrives as plain intent extras (no prefix, no from_notification flag).
        val hasRawFcmData = !fromCustomNotification && extras.getString("type") != null

        if (!fromCustomNotification && !hasRawFcmData) return

        val data = mutableMapOf<String, String>()
        if (fromCustomNotification) {
            for (key in extras.keySet()) {
                if (key.startsWith(CorusFirebaseMessagingService.EXTRA_NOTIF_PREFIX)) {
                    val cleanKey = key.removePrefix(CorusFirebaseMessagingService.EXTRA_NOTIF_PREFIX)
                    extras.getString(key)?.let { data[cleanKey] = it }
                }
            }
        } else {
            for (key in extras.keySet()) {
                extras.getString(key)?.let { data[key] = it }
            }
        }

        val destination = DeepLinkHandler.parseNotificationData(data)
        if (destination != null) {
            analyticsService.logDeepLinkOpened(destination.analyticsType())
            if (destination is DeepLinkDestination.LiveRoom) {
                analyticsService.logEvent("live_push_opened", mapOf(
                    "source" to "push", "room_id" to destination.roomId, "push_type" to destination.analyticsType(),
                ))
            }
            if (data["type"] in listOf("new_release", "concert_announcement")) {
                analyticsService.logEvent("discovery_opened", mapOf("category" to data["type"].orEmpty(),
                    "source" to "push", "destination_type" to data["destinationType"].orEmpty()))
            }
            if (data["type"] == "updates_and_reminders" || data["type"] == "following_activity") {
                analyticsService.logCampaignOpened(
                    campaignId = data["campaignId"] ?: "unknown",
                    runId = data["campaignRunId"] ?: "one_time",
                    destination = data["destinationType"] ?: "home",
                )
            }
            if (data["type"] == "concert_going" && destination is DeepLinkDestination.Concert) {
                analyticsService.logConcertEvent("notification_opened", "push", eventId = destination.eventId, result = "concert_going")
            }
            if (data["type"] == "taste_match") {
                val appState = if (fromCustomNotification) "foreground" else "background_or_terminated"
                analyticsService.logTasteMatchPushOpened(
                    subtype = data["subtype"] ?: "unknown",
                    fromUserId = data["fromUserId"] ?: data["userId"] ?: "",
                    appState = appState,
                )
            }
            _pendingNotificationDestination.value = destination
        }

        // Clear flags so re-launch doesn't re-trigger
        intent.removeExtra(CorusFirebaseMessagingService.EXTRA_FROM_NOTIFICATION)
        if (hasRawFcmData) intent.removeExtra("type")
    }
}
