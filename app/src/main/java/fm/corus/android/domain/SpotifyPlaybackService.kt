package fm.corus.android.domain

import android.content.Context
import android.net.Uri
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerContext
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.locks.ReentrantLock
import javax.inject.Inject
import javax.inject.Provider
import kotlin.concurrent.withLock
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class SpotifyPlaybackError(message: String) : Exception(message) {
    class NotAuthorized : SpotifyPlaybackError("Spotify is not connected.")
    class NotConnected : SpotifyPlaybackError("Couldn't connect to the Spotify app.")
    class SpotifyNotInstalled : SpotifyPlaybackError("Install the Spotify app to play full songs from Corus.")
    class AuthorizationCancelled : SpotifyPlaybackError("Spotify authorization cancelled.")
    class PlaybackUnconfirmed : SpotifyPlaybackError("Couldn’t start Spotify.")
    class ApiError(message: String) : SpotifyPlaybackError(message)
}

/**
 * Full-track Spotify playback via the official App Remote SDK. Audio runs in
 * the Spotify app; Corus controls transport over IPC.
 */
@Singleton
class SpotifyPlaybackService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val spotifyAuthService: SpotifyAuthService,
    private val analyticsService: fm.corus.android.service.AnalyticsService,
    // Provider, not a direct injection: SpotifySaveAutoAdd depends on this
    // service to deliver saves, so a plain field would be a Hilt cycle.
    private val spotifySaveAutoAdd: Provider<SpotifySaveAutoAdd>,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionSeconds = MutableStateFlow(0.0)
    val positionSeconds: StateFlow<Double> = _positionSeconds.asStateFlow()

    private val _durationSeconds = MutableStateFlow(0.0)
    val durationSeconds: StateFlow<Double> = _durationSeconds.asStateFlow()

    private val _currentTrackUri = MutableStateFlow<String?>(null)
    val currentTrackUri: StateFlow<String?> = _currentTrackUri.asStateFlow()

    var currentContextUri: String? = null
        private set
    var currentContextTitle: String? = null
        private set
    var currentContextType: String? = null
        private set
    /** Context changed before the track — user opened a Spotify page. */
    @Volatile
    var contextTakeoverWithoutTrackChange: Boolean = false
        private set

    fun clearContextTakeoverWithoutTrackChange() {
        contextTakeoverWithoutTrackChange = false
    }

    var lastOutgoingTrackUri: String? = null
        private set
    var lastOutgoingPlaybackPosition: Double = 0.0
        private set
    var lastOutgoingDuration: Double = 0.0
        private set
    var lastOutgoingContextUri: String? = null
        private set
    var incomingPlaybackPosition: Double = 0.0
        private set
    var incomingContextUri: String? = null
        private set

    var currentTrackTitle: String? = null
        private set
    var currentTrackArtistName: String? = null
        private set
    var currentTrackAlbumTitle: String? = null
        private set
    /** Raw App Remote `ImageUri.raw` (usually `spotify:image:…`). */
    var currentTrackImageUriRaw: String? = null
        private set

    data class AppRemoteDisplayMetadata(
        val name: String,
        val artistName: String,
        val albumName: String,
        /** HTTPS CDN URL derived from App Remote image URI, when available. */
        val albumArtURL: String? = null,
    )

    /** Display metadata for whatever Spotify is playing — from App Remote, no Web API. */
    fun appRemoteDisplayMetadata(): AppRemoteDisplayMetadata? {
        val name = currentTrackTitle?.takeIf { it.isNotEmpty() } ?: return null
        val artist = currentTrackArtistName?.takeIf { it.isNotEmpty() } ?: return null
        return AppRemoteDisplayMetadata(
            name = name,
            artistName = artist,
            albumName = currentTrackAlbumTitle.orEmpty(),
            albumArtURL = spotifyImageUriToHttps(currentTrackImageUriRaw),
        )
    }

    /** Set on track change until the next player-context event (Android has no context on PlayerState). */
    private var incomingContextAwaitingSinceMs: Long? = null

    var onTrackEnded: (() -> Unit)? = null
    var onPlayerTrackChanged: ((String) -> Unit)? = null
    /** Fired when player context arrives after a track change so queue reconcile can re-run. */
    var onPlayerContextUpdated: (() -> Unit)? = null
    /**
     * Liked Songs / album / artist context. Not cleared during Corus play()
     * so a speculative Control Center jump can still roll back.
     */
    var onLibraryContextDetected: (() -> Unit)? = null
    var onPlayerStateUpdated: (() -> Unit)? = null

    fun isAwaitingIncomingContext(maxWaitMs: Long = 1_500L): Boolean {
        val since = incomingContextAwaitingSinceMs ?: return false
        if (incomingContextUri != null) return false
        return System.currentTimeMillis() - since < maxWaitMs
    }

    private var appRemote: SpotifyAppRemote? = null
    private var playerStateSubscription: Subscription<PlayerState>? = null
    private var playerContextSubscription: Subscription<PlayerContext>? = null

    private var connectDeferred: CompletableDeferred<Unit>? = null
    private var playDeferred: CompletableDeferred<Unit>? = null
    private var pendingPlayUri: String? = null

    private var lastObservedTrackUri: String? = null
    private var lastEndedUri: String? = null
    private var lastAppliedQueueSessionId: Int? = null
    private var lastPositionOnlyApplyTime: Long = 0L

    /**
     * Lock-screen / native Spotify skip can land on a stale queue entry before
     * [applyPlayerState] runs on the main coroutine — pause misrouted tracks on
     * the App Remote callback thread (mirrors iOS `attemptFastPathMisroutePause`).
     */
    private data class FastPathGuardState(
        var expectedURI: String? = null,
        var guardUntilMs: Long = 0L,
        var lastObservedURI: String? = null,
    )

    private val fastPathGuardLock = ReentrantLock()
    private val fastPathGuardState = FastPathGuardState()
    private val livePreview = LiveSpotifyPreviewGuard()
    private var livePreviewReleaseJob: Job? = null

    internal val isLiveListenerPreviewSuspended: Boolean
        get() = fastPathGuardLock.withLock { livePreview.suspended }

    internal fun setLiveListenerPreviewEnvironment(backgrounded: Boolean, allowed: Boolean) {
        fastPathGuardLock.withLock {
            livePreview.backgrounded = backgrounded
            livePreview.allowed = allowed
        }
    }

    internal fun setLiveListenerPreviewBackgrounded(backgrounded: Boolean) {
        fastPathGuardLock.withLock { livePreview.backgrounded = backgrounded }
    }

    private fun livePreviewDeviceUnlocked(): Boolean {
        val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
        val power = context.getSystemService(android.os.PowerManager::class.java)
        return keyguard != null && power != null && !keyguard.isKeyguardLocked &&
            !keyguard.isDeviceLocked && power.isInteractive
    }

    /** Immutable for the player-state callback thread once connected. */
    @Volatile
    private var fastPathAppRemote: SpotifyAppRemote? = null

    @Volatile
    internal var liveListenerTrackUri: String? = null
        set(value) {
            if (field != value || value == null) {
                resetLiveEndPause()
                livePreviewReleaseJob?.cancel()
                livePreviewReleaseJob = null
                fastPathGuardLock.withLock { livePreview.clear() }
            }
            field = value
        }

    private var liveEndPauseJob: Job? = null
    private var liveListenerRevision: Long? = null
    internal var liveListenerEndHeld = false
        private set

    internal fun followLiveListenerTrack(uri: String, revision: Long) {
        liveListenerTrackUri = uri
        if (liveListenerRevision != revision) {
            resetLiveEndPause()
            liveListenerRevision = revision
        }
        fastPathGuardLock.withLock {
            livePreview.follow(uri, revision, android.os.SystemClock.elapsedRealtime(), currentContextUri)
        }
    }

    private fun resetLiveEndPause() {
        liveEndPauseJob?.cancel()
        liveEndPauseJob = null
        liveListenerEndHeld = false
        liveListenerRevision = null
    }

    private fun scheduleLiveEndPause(state: PlayerState) {
        liveEndPauseJob?.cancel()
        liveEndPauseJob = null
        val expected = liveListenerTrackUri ?: return
        val track = state.track ?: return
        val remote = appRemote ?: return
        if (liveListenerEndHeld || state.isPaused || track.duration <= 0 ||
            !spotifyURIsMatch(track.uri.orEmpty(), expected)
        ) return
        // Use the native duration/position rather than the room deadline: a
        // listener may be finishing slightly behind the host. Leave only 300ms
        // for the pause IPC before Spotify can advance its unrelated queue.
        val remaining = track.duration - state.playbackPosition
        val waitMs = (remaining - 300L).coerceAtLeast(0)
        val pauseAt = android.os.SystemClock.elapsedRealtime() + waitMs
        liveEndPauseJob = scope.launch {
            delay(waitMs)
            if (appRemote !== remote || !remote.isConnected || playInFlight ||
                liveListenerTrackUri != expected || !_isPlaying.value
            ) return@launch
            liveListenerEndHeld = true
            pauseImmediately()
            val lateMs = (android.os.SystemClock.elapsedRealtime() - pauseAt).coerceAtLeast(0)
            android.util.Log.i("LiveSpotifyPlayback", "Held Live track end (300ms window, timerLateMs=$lateMs)")
        }
    }

    /**
     * When true, a misrouted skip is replaced with play(expected) on the
     * callback thread (lock screen). When false, only reconcile may decide —
     * so an unlocked Spotify-app pick can relinquish after context arrives.
     */
    @Volatile
    var playExpectedOnMisroute: Boolean = false

    /**
     * While Corus is driving Connect, mute unexpected track changes on the
     * callback thread. Reconcile then force-advances (Control Center Next) or
     * resumes+relinquishes (Liked Songs).
     */
    @Volatile
    var muteUnexpectedWhileConnectPlaying: Boolean = false

    /** URI we paused as an unexpected skip; relinquish must resume this. */
    @Volatile
    var mutedUnexpectedUri: String? = null
        private set

    fun clearMutedUnexpectedUri() {
        mutedUnexpectedUri = null
    }

    /** Next Corus queue URI — unlocked misroutes play this immediately (pause does not stop Spotify). */
    @Volatile
    var queueNextUri: String? = null

    /** Only when Corus is not resumed (home / Spotify / Control Center). Never in the feed. */
    @Volatile
    var playQueueNextOnUnexpected: Boolean = false

    /** Expected URI we already issued play() for after a misrouted skip. */
    @Volatile
    private var fastPathRedirectUri: String? = null
    @Volatile
    private var fastPathRedirectUntilMs: Long = 0L

    private var proactiveReconnectJob: kotlinx.coroutines.Job? = null
    private var seekJob: kotlinx.coroutines.Job? = null
    private var lastProactiveReconnectAttempt: Long = 0L
    /** When true, silent reconnect is blocked (external-mirror scroll-perf disconnect). */
    @Volatile
    private var proactiveReconnectSuppressed: Boolean = false

    /** Blocks overlapping [trySilentReconnectIfNeeded] while a play tap is connecting. */
    @Volatile
    private var playInFlight: Boolean = false

    val isConnected: Boolean get() = appRemote?.isConnected == true

    companion object {
        private const val PROACTIVE_RECONNECT_DEBOUNCE_MS = 5_000L
        private const val PLAY_TIMEOUT_MS = 15_000L
        private const val CONNECTED_PLAY_TIMEOUT_MS = 4_000L
        /** iOS `cachedConnectMaxAttempts` — Spotify is often just waking after idle. */
        private const val SILENT_CONNECT_MAX_ATTEMPTS = 3
        /** Swallow misrouted player-state events while play(expected) is in flight. */
        private const val FAST_PATH_REDIRECT_MS = 2_000L
        private const val LAST_USAGE_KEY = "fm.corus.spotify.lastAppRemoteUsage"
        private const val PREFS_NAME = "corus_prefs"

        fun normalizedSpotifyTrackId(trackId: String): String = when {
            trackId.startsWith("am:") -> trackId.removePrefix("am:")
            trackId.startsWith("sc:") -> trackId.removePrefix("sc:")
            else -> trackId
        }

        fun isSpotifyAppInstalled(context: Context): Boolean =
            context.packageManager.getLaunchIntentForPackage("com.spotify.music") != null

        private fun spotifyTrackIdFromUri(uri: String): String? =
            uri.removePrefix("spotify:track:").takeIf { uri.startsWith("spotify:track:") }

        fun spotifyURIsMatch(a: String, b: String): Boolean {
            if (a == b) return true
            val aId = spotifyTrackIdFromUri(a) ?: return false
            val bId = spotifyTrackIdFromUri(b) ?: return false
            return normalizedSpotifyTrackId(aId) == normalizedSpotifyTrackId(bId)
        }
    }

    /**
     * Arm the delegate fast-path so a misrouted native Spotify skip is paused
     * before the async [applyPlayerState] coroutine runs.
     */
    fun setFastPathPlaybackGuard(
        expectedURI: String,
        fromCurrentURI: String? = null,
        durationMs: Long = 8_000L,
    ) {
        fastPathGuardLock.withLock {
            fastPathGuardState.expectedURI = expectedURI
            fastPathGuardState.guardUntilMs = System.currentTimeMillis() + durationMs
            if (!fromCurrentURI.isNullOrEmpty()) {
                fastPathGuardState.lastObservedURI = fromCurrentURI
            }
        }
    }

    fun clearFastPathPlaybackGuard() {
        fastPathRedirectUri = null
        fastPathRedirectUntilMs = 0L
        fastPathGuardLock.withLock {
            fastPathGuardState.expectedURI = null
            fastPathGuardState.guardUntilMs = 0L
        }
    }

    fun trySilentReconnectIfNeeded() {
        scheduleProactiveReconnect()
    }

    fun suppressProactiveReconnect() {
        proactiveReconnectSuppressed = true
        proactiveReconnectJob?.cancel()
        proactiveReconnectJob = null
    }

    fun allowProactiveReconnect() {
        proactiveReconnectSuppressed = false
    }

    /**
     * Drop App Remote without pausing Spotify audio — used when Corus yields
     * after the user started something else in the Spotify app (iOS parity).
     * Keeps last position/duration/uri so callers can seed local scrubber math.
     */
    fun disconnectPreservingPlayback() {
        resetLiveEndPause()
        clearFastPathPlaybackGuard()
        suppressProactiveReconnect()
        proactiveReconnectJob?.cancel()
        seekJob?.cancel()
        cancelPendingContinuations()
        cancelSubscription(playerStateSubscription)
        playerStateSubscription = null
        cancelSubscription(playerContextSubscription)
        playerContextSubscription = null
        appRemote?.let { remote ->
            if (remote.isConnected) {
                runCatching { SpotifyAppRemote.disconnect(remote) }
            }
        }
        appRemote = null
        fastPathAppRemote = null
        _isPlaying.value = false
    }

    /** Await a silent reconnect (or no-op if already connected / suppressed). */
    suspend fun attemptSilentReconnect(): Boolean {
        if (isConnected) return true
        if (proactiveReconnectSuppressed) return false
        if (spotifyAuthService.cachedAccessToken() == null && !hasRecentUsage()) return false
        proactiveReconnectJob?.cancel()
        lastProactiveReconnectAttempt = System.currentTimeMillis()
        return runCatching {
            connect(showAuthView = false)
            subscribePlayerState()
            subscribePlayerContext()
            markRecentUsage()
            isConnected
        }.getOrDefault(false)
    }

    /** Handle `corus://spotify-auth` callbacks from App Remote authorization. */
    fun handleRedirectUri(uri: Uri): Boolean {
        if (uri.scheme != "corus" || uri.host != "spotify-auth") return false

        val error = uri.getQueryParameter("error")
        if (error != null) {
            if (error.equals("access_denied", ignoreCase = true)) {
                analyticsService.logSpotifyAuthConnectCancelled()
            } else {
                analyticsService.logSpotifyAuthConnectFailed(error)
            }
            connectDeferred?.let { if (it.isActive) it.completeExceptionally(SpotifyPlaybackError.NotAuthorized()) }
            connectDeferred = null
            playDeferred?.let { if (it.isActive) it.completeExceptionally(SpotifyPlaybackError.NotAuthorized()) }
            playDeferred = null
            return true
        }

        val token = uri.getQueryParameter("access_token")
            ?: uri.fragment?.split("&")?.firstOrNull { it.startsWith("access_token=") }
                ?.removePrefix("access_token=")
        if (!token.isNullOrBlank()) {
            spotifyAuthService.storeAppRemoteAccessToken(token)
            analyticsService.logSpotifyAuthConnected("app_remote")
            analyticsService.setSpotifyFullPlaybackConnected(true)
            android.util.Log.i("SpotifyPlayback", "Auth redirect received — reconnecting App Remote")
            scope.launch {
                runCatching { connect(showAuthView = false) }
                    .onFailure { error ->
                        android.util.Log.w(
                            "SpotifyPlayback",
                            "Post-redirect connect failed: ${error.message}",
                        )
                    }
            }
            return true
        }
        return false
    }

    /** Settings → Link with no current track: hop to Spotify for App Remote consent. */
    suspend fun authorizeForLink() {
        if (!isSpotifyAppInstalled(context)) return
        allowProactiveReconnect()
        ensureAuthorizedAndConnected(requireInteractiveAuth = true)
    }

    internal suspend fun canPlayOnDemandForLive(): Boolean? {
        val remote = appRemote?.takeIf { it.isConnected } ?: return null
        return withTimeoutOrNull(3_000) {
            suspendCancellableCoroutine { continuation ->
                remote.userApi.getCapabilities()
                    .setResultCallback { if (continuation.isActive) continuation.resume(it.canPlayOnDemand) }
                    .setErrorCallback { if (continuation.isActive) continuation.resume(null) }
            }
        }
    }

    suspend fun play(
        spotifyTrackId: String,
        uri: String?,
        replaceQueue: Boolean = true,
        queueSessionId: Int? = null,
        confirmPlayback: Boolean = false,
        allowInteractiveRecovery: suspend () -> Boolean = { true },
    ) {
        playInFlight = true
        try {
            playInternal(spotifyTrackId, uri, replaceQueue, queueSessionId, confirmPlayback, allowInteractiveRecovery)
            analyticsService.logSpotifyFullSongPlayStarted(spotifyTrackId, "spotify")
            analyticsService.setSpotifyFullPlaybackConnected(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            analyticsService.logSpotifyFullSongPlayFailed(
                spotifyTrackId,
                e.message ?: e.javaClass.simpleName,
            )
            throw e
        } finally {
            playInFlight = false
        }
    }

    private suspend fun playInternal(
        spotifyTrackId: String,
        uri: String?,
        replaceQueue: Boolean,
        queueSessionId: Int?,
        confirmPlayback: Boolean,
        allowInteractiveRecovery: suspend () -> Boolean,
    ) {
        // External-mirror disconnect suppresses silent reconnect — Corus play
        // must be allowed to open App Remote again.
        allowProactiveReconnect()
        if (!isSpotifyAppInstalled(context)) {
            throw SpotifyPlaybackError.SpotifyNotInstalled()
        }

        val trackUri = normalizedUri(spotifyTrackId, uri)
        val needsQueueReset = replaceQueue && shouldResetNativeQueue(queueSessionId)

        if (isConnected && !needsQueueReset) {
            try {
                withPlayTimeout(CONNECTED_PLAY_TIMEOUT_MS) { playUri(trackUri) }
                if (confirmPlayback) confirmRequestedPlayback(trackUri)
            } catch (error: SpotifyPlaybackError) {
                currentCoroutineContext().ensureActive()
                if (!SpotifyConnectWake.shouldRecoverConnectedPlay(error)) throw error
                disconnectAppRemotePreservingToken()
                if (!allowInteractiveRecovery()) {
                    if (playWithSilentConnectRetries(trackUri, queueSessionId, confirmPlayback)) return
                    throw error
                }
                android.util.Log.w("SpotifyPlayback", "Connected play failed; reopening Spotify")
                wakeSpotifyAndPlay(trackUri, queueSessionId, confirmPlayback)
                return
            }
            queueSessionId?.let { lastAppliedQueueSessionId = it }
            markRecentUsage()
            return
        }

        if (needsQueueReset) {
            clearStaleSpotifyQueue()
        }

        // Returning users: always try silent first, whatever [SpotifyAuthService]
        // holds. The App Remote grant lives in the Spotify app, not here:
        // [ConnectionParams] carries only the client id and redirect URI, and the
        // cached token is never handed to the SDK — it only records that we
        // authorized once, and it expires after an hour with no refresh. Gating
        // this attempt on that token sent every play tap past the hour into
        // auth-lib's consent flow, which on devices that fall back to its WebView
        // handler paints a full-screen "Loading…" dialog over Corus.
        //
        // After Corus has been sitting idle, the first silent IPC often fails
        // because Spotify is asleep — iOS retries (`playWithCachedToken`) before
        // re-auth. Wiping the token on that miss forced the Loading… WebView
        // and then a false "No preview available" fallback.
        //
        // First Link (never used App Remote in this install): skip silent.
        // There is no grant yet, so those retries just spin the mini-player
        // "buffering" chrome for several seconds before Spotify's Agree page.
        if (hasPriorAppRemoteSession()) {
            if (playWithSilentConnectRetries(trackUri, queueSessionId, confirmPlayback)) return
            android.util.Log.w("SpotifyPlayback", "Silent reconnect failed, opening Spotify auth")
        } else {
            android.util.Log.i("SpotifyPlayback", "No prior App Remote session — opening Spotify auth")
        }
        // Auth opens/wakes Spotify. Do not share the 15s play timeout with that
        // trip — leftover budget is too short for App Remote after a cold start,
        // which is what produced a false "No preview available".
        if (!allowInteractiveRecovery()) throw SpotifyPlaybackError.NotConnected()
        wakeSpotifyAndPlay(trackUri, queueSessionId, confirmPlayback)
    }

    private suspend fun wakeSpotifyAndPlay(trackUri: String, queueSessionId: Int?, confirmPlayback: Boolean) {
        authorizeInteractively()
        playAfterWakingSpotify(trackUri, queueSessionId)
        if (confirmPlayback) confirmRequestedPlayback(trackUri)
    }

    private suspend fun confirmRequestedPlayback(uri: String) {
        val confirmed = awaitSpotifyPlayback {
            val playerState = try {
                refreshState(timeoutMs = 1_000)
            } catch (error: SpotifyPlaybackError.ApiError) {
                if (!SpotifyConnectWake.shouldRecoverConnectedPlay(error)) throw error
                null
            }
            playerState != null && !playerState.isPaused &&
                playerState.track?.uri?.let { spotifyURIsMatch(it, uri) } == true
        }
        if (!confirmed) throw SpotifyPlaybackError.PlaybackUnconfirmed()
    }

    /**
     * Silent App Remote connect + play, retried on dropped IPC. Returns true
     * when playback was handed off. Does **not** clear the cached token on
     * transport failures — only [SpotifyPlaybackError.NotAuthorized] discards
     * the session.
     */
    private suspend fun playWithSilentConnectRetries(
        trackUri: String,
        queueSessionId: Int?,
        confirmPlayback: Boolean,
    ): Boolean {
        repeat(SILENT_CONNECT_MAX_ATTEMPTS) { attempt ->
            try {
                withPlayTimeout {
                    connect(showAuthView = false)
                    playUri(trackUri)
                }
                if (confirmPlayback) confirmRequestedPlayback(trackUri)
                queueSessionId?.let { lastAppliedQueueSessionId = it }
                markRecentUsage()
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cancelPendingContinuations()
                android.util.Log.w(
                    "SpotifyPlayback",
                    "Silent connect failed (attempt ${attempt + 1}/$SILENT_CONNECT_MAX_ATTEMPTS): ${e.message}",
                )
                if (shouldDiscardSession(e)) {
                    discardStaleAppRemoteSession()
                    return false
                }
                disconnectAppRemotePreservingToken()
                // Hung connect = Spotify isn't listening. More silent 15s
                // waits won't wake it — go open Spotify instead.
                if (e is SpotifyPlaybackError.PlaybackUnconfirmed || SpotifyConnectWake.shouldAbandonSilentRetries(e)) {
                    return false
                }
                if (attempt < SILENT_CONNECT_MAX_ATTEMPTS - 1) {
                    delay((attempt + 1) * 350L)
                }
            }
        }
        return false
    }

    /** Only wipe the cached token when Spotify explicitly rejected authorization. */
    private fun shouldDiscardSession(error: Exception): Boolean =
        error is SpotifyPlaybackError.NotAuthorized

    /**
     * Drop App Remote without clearing the cached grant. The next [play]
     * must reconnect — [playUri] on a zombie IPC after a long freeze is
     * what returned success with no audio.
     */
    fun disconnectPreservingToken() {
        disconnectAppRemotePreservingToken()
    }

    private fun disconnectAppRemotePreservingToken() {
        resetLiveEndPause()
        val remote = appRemote
        if (remote != null) {
            runCatching {
                if (remote.isConnected) SpotifyAppRemote.disconnect(remote)
            }
        }
        appRemote = null
        fastPathAppRemote = null
        cancelSubscription(playerStateSubscription)
        playerStateSubscription = null
        cancelSubscription(playerContextSubscription)
        playerContextSubscription = null
    }

    /**
     * Silent App Remote connect, or auth-lib login first when [requireInteractiveAuth].
     * Avoids ConnectionParams.showAuthView(true), which Android 14+ blocks when Spotify
     * is not already in the foreground.
     */
    /**
     * Spotify was just opened by auth-lib. App Remote often isn't listening
     * on the first try — retry with a dedicated timeout.
     */
    private suspend fun playAfterWakingSpotify(
        trackUri: String,
        queueSessionId: Int?,
    ) {
        var lastError: Exception? = null
        repeat(SpotifyConnectWake.POST_AUTH_CONNECT_MAX_ATTEMPTS) { attempt ->
            try {
                withPlayTimeout(SpotifyConnectWake.POST_AUTH_CONNECT_TIMEOUT_MS) {
                    if (!isConnected) connect(showAuthView = false)
                    playUri(trackUri)
                }
                queueSessionId?.let { lastAppliedQueueSessionId = it }
                markRecentUsage()
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                android.util.Log.w(
                    "SpotifyPlayback",
                    "Post-auth connect failed (attempt ${attempt + 1}/" +
                        "${SpotifyConnectWake.POST_AUTH_CONNECT_MAX_ATTEMPTS}): ${e.message}",
                )
                disconnectAppRemotePreservingToken()
                if (attempt < SpotifyConnectWake.POST_AUTH_CONNECT_MAX_ATTEMPTS - 1) {
                    delay((attempt + 1) * 400L)
                }
            }
        }
        throw lastError ?: SpotifyPlaybackError.NotConnected()
    }

    private suspend fun ensureAuthorizedAndConnected(requireInteractiveAuth: Boolean) {
        if (isConnected) return
        if (requireInteractiveAuth) authorizeInteractively()
        connect(showAuthView = false)
    }

    private suspend fun authorizeInteractively() {
        android.util.Log.i("SpotifyPlayback", "Starting interactive Spotify auth (auth-lib)")
        val token = try {
            SpotifyConnectContext.awaitInteractiveAuthorization()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SpotifyPlaybackError.AuthorizationCancelled) {
            analyticsService.logSpotifyAuthConnectCancelled()
            throw e
        } catch (e: Exception) {
            analyticsService.logSpotifyAuthConnectFailed(e.message ?: e.javaClass.simpleName)
            throw e
        }
        spotifyAuthService.storeAppRemoteAccessToken(token)
        analyticsService.logSpotifyAuthConnected("app_remote")
        analyticsService.setSpotifyFullPlaybackConnected(true)
        android.util.Log.i("SpotifyPlayback", "Interactive auth succeeded — connecting App Remote")
    }

    private suspend fun connect(showAuthView: Boolean) {
        if (isConnected) return
        val connectContext = SpotifyConnectContext.currentActivity() ?: context
        if (showAuthView && SpotifyConnectContext.currentActivity() == null) {
            android.util.Log.w(
                "SpotifyPlayback",
                "connect(showAuthView=true) without Activity — auth UI may not appear",
            )
        }
        android.util.Log.i(
            "SpotifyPlayback",
            "App Remote connect(showAuthView=$showAuthView, context=${connectContext.javaClass.simpleName})",
        )
        suspendCancellableCoroutine { cont ->
            val deferred = CompletableDeferred<Unit>()
            connectDeferred = deferred

            cont.invokeOnCancellation {
                connectDeferred = null
            }

            // Single resume path: redirect callbacks, SDK listeners, and
            // cancelPendingContinuations() all complete [connectDeferred];
            // only [invokeOnCompletion] resumes the coroutine (once).
            deferred.invokeOnCompletion { cause ->
                connectDeferred = null
                if (!cont.isActive) return@invokeOnCompletion
                when (cause) {
                    null -> cont.resume(Unit)
                    else -> {
                        val error = cause as? Exception ?: SpotifyPlaybackError.NotConnected()
                        cont.resumeWithException(error)
                    }
                }
            }

            val params = ConnectionParams.Builder(SpotifyAuthService.CLIENT_ID)
                .setRedirectUri(SpotifyAuthService.REDIRECT_URI)
                .showAuthView(showAuthView)
                .build()
            SpotifyAppRemote.connect(
                connectContext,
                params,
                object : Connector.ConnectionListener {
                    override fun onConnected(remote: SpotifyAppRemote) {
                        if (!deferred.isActive || !cont.isActive) {
                            SpotifyAppRemote.disconnect(remote)
                            return
                        }
                        appRemote = remote
                        fastPathAppRemote = remote
                        subscribePlayerState()
                        subscribePlayerContext()
                        if (deferred.isActive) deferred.complete(Unit)
                        spotifySaveAutoAdd.get().flushPendingLibraryAdds()
                    }

                    override fun onFailure(error: Throwable) {
                        val wrapped = SpotifyPlaybackError.ApiError(
                            error.message ?: "Couldn't connect to Spotify",
                        )
                        if (deferred.isActive) deferred.completeExceptionally(wrapped)
                    }
                },
            )
        }
    }

    internal fun resetUnresponsiveLiveHostConnection(): Boolean {
        if (playInFlight || proactiveReconnectSuppressed || connectDeferred != null || playDeferred != null) return false
        disconnectAppRemotePreservingToken()
        return true
    }

    /** Only for a confirmed empty player after reconnecting an active Live host. */
    internal suspend fun cueEmptyLiveHostPlayer(uri: String): Boolean {
        if (playInFlight || proactiveReconnectSuppressed || !isConnected ||
            playDeferred != null ||
            !uri.startsWith("spotify:track:")
        ) return false
        return try {
            withTimeoutOrNull(2_000L) { playUri(uri); true } == true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun playUri(uri: String) {
        val remote = appRemote ?: throw SpotifyPlaybackError.NotConnected()
        suspendCancellableCoroutine { cont ->
            val deferred = CompletableDeferred<Unit>()
            playDeferred = deferred

            cont.invokeOnCancellation {
                playDeferred = null
            }

            deferred.invokeOnCompletion { cause ->
                playDeferred = null
                if (!cont.isActive) return@invokeOnCompletion
                when (cause) {
                    null -> cont.resume(Unit)
                    else -> {
                        val error = cause as? Exception ?: SpotifyPlaybackError.NotConnected()
                        cont.resumeWithException(error)
                    }
                }
            }

            val result = remote.playerApi.play(uri)
            result.setResultCallback { _ ->
                if (!cont.isActive || !deferred.isActive || appRemote !== remote) return@setResultCallback
                _currentTrackUri.value = uri
                _isPlaying.value = true
                if (deferred.isActive) deferred.complete(Unit)
            }
            result.setErrorCallback { error ->
                val wrapped = SpotifyPlaybackError.ApiError(
                    error.message ?: "Couldn't play in Spotify",
                )
                if (deferred.isActive) deferred.completeExceptionally(wrapped)
            }
        }
        subscribePlayerState()
        subscribePlayerContext()
    }

    private fun subscribePlayerContext() {
        val remote = appRemote ?: return
        cancelSubscription(playerContextSubscription)
        playerContextSubscription = remote.playerApi.subscribeToPlayerContext().setEventCallback { ctx ->
            scope.launch {
                if (fastPathAppRemote === remote) applyPlayerContext(ctx)
            }
        }
    }

    private fun applyPlayerContext(ctx: PlayerContext) {
        val newUri = ctx.uri?.takeIf { it.isNotEmpty() } ?: return
        if (liveListenerTrackUri != null && newUri != currentContextUri) {
            android.util.Log.d("LiveSpotifyPlayback", "Live Spotify context uri=$newUri expected=$liveListenerTrackUri")
        }
        val preview = fastPathGuardLock.withLock {
            livePreview.context(newUri, android.os.SystemClock.elapsedRealtime(), livePreviewDeviceUnlocked(), playInFlight)
        }
        if (preview != null) {
            fastPathAppRemote?.let { releaseLiveListenerForPreview(it, preview) }
            return
        }
        if (isLiveListenerPreviewSuspended) return
        val previousCurrent = currentContextUri
        val wasAwaitingContext = incomingContextAwaitingSinceMs != null
        if (wasAwaitingContext || incomingContextUri == null || incomingContextUri != newUri) {
            incomingContextUri = newUri
            incomingContextAwaitingSinceMs = null
        }
        currentContextUri = newUri
        currentContextTitle = ctx.title
        currentContextType = ctx.type
        val libraryPick = SpotifyConnectFastPath.contextLooksLikeLibraryPick(
            uri = newUri,
            type = ctx.type,
            title = ctx.title,
        )
        // Track already changed (CC Next) vs user opened a Spotify page first.
        if (!wasAwaitingContext && newUri != previousCurrent && previousCurrent != null) {
            contextTakeoverWithoutTrackChange = true
        }
        if (libraryPick) {
            onLibraryContextDetected?.invoke()
        }
        if (wasAwaitingContext || newUri != previousCurrent) {
            onPlayerContextUpdated?.invoke()
        }
    }

    private fun subscribePlayerState() {
        val remote = appRemote ?: return
        cancelSubscription(playerStateSubscription)
        playerStateSubscription = remote.playerApi.subscribeToPlayerState().setEventCallback { state ->
            if (fastPathAppRemote !== remote) return@setEventCallback
            val liveUri = liveListenerTrackUri
            if (pauseUnexpectedLiveTrack(remote, state)) return@setEventCallback
            // Pause + play(expected) on this thread. Don't reconcile the wrong
            // URI — that would pauseImmediately the redirect we just issued.
            if (liveUri == null && attemptFastPathMisroutePause(state)) return@setEventCallback
            scope.launch {
                runCatching { applyPlayerState(state) }.onFailure { error ->
                    android.util.Log.w("SpotifyPlayback", "applyPlayerState failed: ${error.message}")
                }
            }
        }
    }

    internal fun pauseUnexpectedLiveTrack(remote: SpotifyAppRemote, state: PlayerState): Boolean {
        if (isLiveListenerPreviewSuspended) return true
        val expectedUri = liveListenerTrackUri ?: return false
        val uri = state.track?.uri?.takeIf(String::isNotBlank) ?: return false
        if (spotifyURIsMatch(uri, expectedUri)) {
            fastPathGuardLock.withLock {
                livePreview.observe(state.playbackPosition, state.track.duration, state.isPaused,
                    android.os.SystemClock.elapsedRealtime())
            }
            return false
        }
        val preview = fastPathGuardLock.withLock {
            livePreview.mismatch(uri, state.isPaused, android.os.SystemClock.elapsedRealtime(),
                livePreviewDeviceUnlocked(), playInFlight)
        }
        if (preview != null) {
            releaseLiveListenerForPreview(remote, preview)
            return true
        }
        // Keep rejecting stale queue tracks throughout play/confirmation. A play
        // request can take time to replace Spotify's native queue playback.
        // Ignore its pause acknowledgement too: ingesting it can cancel the
        // room track's end timer or overwrite the new track's playback state.
        if (!state.isPaused) {
            remote.playerApi.pause().setResultCallback { }
            android.util.Log.i("LiveSpotifyPlayback", "Paused Spotify queue playback while following a Live room")
        }
        return true
    }

    private fun releaseLiveListenerForPreview(remote: SpotifyAppRemote, selection: LiveSpotifyPreviewGuard.Selection) {
        android.util.Log.i("LiveSpotifyPlayback", "Listener preview selected uri=${selection.uri} resume=${selection.resume}")
        livePreviewReleaseJob?.cancel()
        livePreviewReleaseJob = scope.launch {
            if (!fastPathGuardLock.withLock { livePreview.isCurrent(selection) } || appRemote !== remote) return@launch
            resetLiveEndPause()
            if (selection.resume) {
                // Spotify can acknowledge resume before the earlier protective
                // pause actually takes effect. Observe that pause first, then
                // resume the selected track and confirm it advances.
                if (!awaitLivePreviewState(remote, selection, paused = true)) {
                    android.util.Log.w("LiveSpotifyPlayback", "Preview pause was not confirmed; keeping Live suspended")
                    return@launch
                }
                android.util.Log.i("LiveSpotifyPlayback", "Listener preview pause confirmed; resuming selection")
                if (withTimeoutOrNull(1_500) { resume() } != true) {
                    android.util.Log.w("LiveSpotifyPlayback", "Could not resume listener preview; keeping Live suspended")
                    return@launch
                }
            }
            if (!awaitLivePreviewState(remote, selection, paused = false)) {
                android.util.Log.w("LiveSpotifyPlayback", "Preview playback was not confirmed; keeping Live suspended")
                return@launch
            }
            android.util.Log.i("LiveSpotifyPlayback", "Listener preview playback confirmed advancing")
            currentCoroutineContext().ensureActive()
            if (!fastPathGuardLock.withLock { livePreview.isCurrent(selection) } || appRemote !== remote || playInFlight) return@launch
            disconnectPreservingPlayback()
            android.util.Log.i("LiveSpotifyPlayback", "Listener preview detached; room following suspended")
        }
    }

    private suspend fun awaitLivePreviewState(
        remote: SpotifyAppRemote,
        selection: LiveSpotifyPreviewGuard.Selection,
        paused: Boolean,
    ): Boolean = withTimeoutOrNull(2_000) {
        var previousPosition: Long? = null
        while (appRemote === remote && !playInFlight &&
            fastPathGuardLock.withLock { livePreview.isCurrent(selection) }
        ) {
            val state = try { refreshState(timeoutMs = 500) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { null }
            if (state?.track?.uri?.let { spotifyURIsMatch(it, selection.uri) } == true && state.isPaused == paused) {
                if (paused) return@withTimeoutOrNull true
                val previous = previousPosition
                if (previous != null && state.playbackPosition - previous >= 100) return@withTimeoutOrNull true
                previousPosition = state.playbackPosition
            } else {
                previousPosition = null
            }
            delay(100)
        }
        false
    } ?: false

    /**
     * On the lock screen, pause a misrouted native skip on the App Remote
     * callback thread and immediately play the expected Corus URI so we don't
     * wait for MainActor reconcile. Unlocked, leave the event for reconcile so
     * a Spotify-app pick (Liked Songs, album) can relinquish after context.
     *
     * @return true when this event was handled here and must not be reconciled.
     */
    private fun attemptFastPathMisroutePause(state: PlayerState): Boolean {
        val track = state.track ?: return false
        val uri = track.uri ?: return false
        if (uri.isEmpty()) return false

        val now = System.currentTimeMillis()
        val redirectTo = fastPathRedirectUri
        if (redirectTo != null) {
            if (now > fastPathRedirectUntilMs) {
                fastPathRedirectUri = null
            } else if (spotifyURIsMatch(uri, redirectTo)) {
                fastPathRedirectUri = null
                return false
            } else {
                if (!state.isPaused) {
                    fastPathAppRemote?.playerApi?.pause()?.setResultCallback { }
                }
                return true
            }
        }

        if (state.isPaused) return false

        // Podcasts, audiobooks and local files can never be a misrouted skip into
        // Corus's stale Spotify queue — there is no such content on Corus, so the
        // user started it in the Spotify app. Disarm instead of pausing it.
        if (SpotifyContentUri.kindOf(uri) != SpotifyContentKind.TRACK) {
            fastPathGuardLock.withLock {
                fastPathGuardState.expectedURI = null
                fastPathGuardState.guardUntilMs = 0L
            }
            return false
        }

        val expectedToPlay = fastPathGuardLock.withLock {
            val expected = fastPathGuardState.expectedURI
            if (expected == null || now >= fastPathGuardState.guardUntilMs) return@withLock null
            val trackChanged = fastPathGuardState.lastObservedURI?.let { last ->
                !spotifyURIsMatch(last, uri)
            } ?: true
            if (!trackChanged) return@withLock null
            fastPathGuardState.lastObservedURI = uri
            if (spotifyURIsMatch(uri, expected)) return@withLock null
            expected
        }

        if (expectedToPlay == null) {
            return false
        }

        // Unlocked: never play(next) here. Immediate play stomps Liked Songs
        // before collection arrives. Reconcile waits, then force-advances.
        if (!playExpectedOnMisroute) {
            return false
        }

        val remote = fastPathAppRemote ?: return false
        fastPathRedirectUri = expectedToPlay
        fastPathRedirectUntilMs = now + FAST_PATH_REDIRECT_MS
        remote.playerApi.pause().setResultCallback { _isPlaying.value = false }
        remote.playerApi.play(expectedToPlay).setResultCallback { _isPlaying.value = true }
        return true
    }

    private fun applyPlayerState(state: PlayerState) {
        if (isLiveListenerPreviewSuspended) return
        val track = state.track
        if (track == null) {
            scheduleLiveEndPause(state)
            // Spotify emits empty player state during connect/handoff/disconnect.
            _isPlaying.value = !state.isPaused
            _positionSeconds.value = state.playbackPosition / 1000.0
            currentTrackImageUriRaw = null
            onPlayerStateUpdated?.invoke()
            return
        }

        val uri = track.uri ?: ""
        val playing = !state.isPaused
        currentTrackTitle = track.name
        currentTrackArtistName = track.artist?.name
        currentTrackAlbumTitle = track.album?.name
        currentTrackImageUriRaw = track.imageUri?.raw?.takeIf { it.isNotBlank() }
        val playStateChanged = _isPlaying.value != playing
        val trackChanged = uri.isNotEmpty() && uri != lastObservedTrackUri
        val newPosition = state.playbackPosition / 1000.0
        val newDuration = (track.duration / 1000.0).coerceAtLeast(0.0)

        if (trackChanged) {
            if (SpotifyConnectFastPath.contextLooksLikeLibraryPick(incomingContextUri) ||
                SpotifyConnectFastPath.contextLooksLikeLibraryPick(currentContextUri)
            ) {
                onLibraryContextDetected?.invoke()
            }
            val matchedExpected = fastPathGuardLock.withLock {
                val now = System.currentTimeMillis()
                val expected = fastPathGuardState.expectedURI
                expected != null &&
                    now < fastPathGuardState.guardUntilMs &&
                    spotifyURIsMatch(uri, expected)
            }
            if (matchedExpected) {
                clearFastPathPlaybackGuard()
            }

            lastOutgoingTrackUri = lastObservedTrackUri
            lastOutgoingPlaybackPosition = _positionSeconds.value
            lastOutgoingDuration = _durationSeconds.value
            lastOutgoingContextUri = currentContextUri
            incomingPlaybackPosition = newPosition
            // iOS reads state.contextURI in the same callback; Android only gets context
            // from subscribeToPlayerContext, so leave incoming null until applyPlayerContext.
            incomingContextUri = null
            incomingContextAwaitingSinceMs = System.currentTimeMillis()
            lastObservedTrackUri = uri
            onPlayerTrackChanged?.invoke(uri)
        }

        _isPlaying.value = playing
        _positionSeconds.value = newPosition
        _durationSeconds.value = newDuration
        _currentTrackUri.value = uri.takeIf { it.isNotEmpty() }
        scheduleLiveEndPause(state)

        onPlayerStateUpdated?.invoke()

        if (!playStateChanged && !trackChanged) {
            val now = System.currentTimeMillis()
            if (now - lastPositionOnlyApplyTime < 450) return
            lastPositionOnlyApplyTime = now
        }

        if (state.isPaused &&
            _durationSeconds.value > 0 &&
            _positionSeconds.value >= _durationSeconds.value - 1.5 &&
            lastEndedUri != uri
        ) {
            lastEndedUri = uri
            onTrackEnded?.invoke()
        }
    }

    /** @return false if App Remote wasn't connected or the pause call failed. */
    suspend fun pause(): Boolean {
        val remote = appRemote
        if (remote == null || !remote.isConnected) {
            _isPlaying.value = false
            return false
        }
        return runCatching {
            awaitPlayerApiVoid(
                onSuccess = { _isPlaying.value = false },
            ) { it.playerApi.pause() }
            true
        }.getOrDefault(false)
    }

    /** Fire-and-forget pause for skip recovery (see iOS `pauseImmediately`). */
    fun pauseImmediately() {
        val remote = appRemote
        if (remote == null || !remote.isConnected) {
            _isPlaying.value = false
            return
        }
        remote.playerApi.pause().setResultCallback { _isPlaying.value = false }
        _isPlaying.value = false
    }

    /** Fire-and-forget resume after an away-misroute mute so a Liked Song isn't left paused. */
    fun resumeImmediately() {
        val remote = appRemote
        if (remote == null || !remote.isConnected) return
        remote.playerApi.resume().setResultCallback { _isPlaying.value = true }
        _isPlaying.value = true
    }

    /** @return false if App Remote wasn't connected or the resume call failed. */
    suspend fun resume(): Boolean {
        val remote = appRemote ?: return false
        if (!remote.isConnected) return false
        return runCatching {
            awaitPlayerApiVoid(
                onSuccess = { _isPlaying.value = true },
            ) { it.playerApi.resume() }
            true
        }.getOrDefault(false)
    }

    /** @return false if App Remote wasn't connected or the seek call failed. */
    suspend fun seek(toSeconds: Double): Boolean {
        val remote = appRemote ?: return false
        if (!remote.isConnected) return false
        val seconds = maxOf(0.0, toSeconds)
        val ms = (seconds * 1000).toLong()
        // Optimistic + await (iOS parity). The old fire-and-forget job returned
        // before seekTo finished, so Corus re-anchored while App Remote still
        // reported the pre-scrub position.
        seekJob?.cancel()
        _positionSeconds.value = seconds
        val job = scope.async {
            awaitPlayerApiVoid(
                onSuccess = { _positionSeconds.value = seconds },
            ) { it.playerApi.seekTo(ms) }
        }
        seekJob = job
        return try {
            job.await()
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.w("SpotifyPlayback", "seek failed: ${error.message}")
            false
        }
    }

    fun cancelPendingPlayRequest() {
        cancelPendingContinuations()
    }

    private suspend fun clearStaleSpotifyQueue() {
        proactiveReconnectJob?.cancel()
        cancelPendingContinuations()
        lastObservedTrackUri = null
        lastEndedUri = null
        val remote = appRemote
        if (remote?.isConnected == true) {
            runCatching { pause() }
            SpotifyAppRemote.disconnect(remote)
            appRemote = null
            fastPathAppRemote = null
            cancelSubscription(playerStateSubscription)
            playerStateSubscription = null
            cancelSubscription(playerContextSubscription)
            playerContextSubscription = null
            delay(150)
        }
        cancelPendingContinuations()
    }

    fun stop() {
        liveListenerTrackUri = null
        resetLiveEndPause()
        clearFastPathPlaybackGuard()
        proactiveReconnectJob?.cancel()
        seekJob?.cancel()
        cancelPendingContinuations()
        cancelSubscription(playerStateSubscription)
        playerStateSubscription = null
        cancelSubscription(playerContextSubscription)
        playerContextSubscription = null
        appRemote?.let { remote ->
            if (remote.isConnected) {
                runCatching { remote.playerApi.pause().setResultCallback { } }
            }
            SpotifyAppRemote.disconnect(remote)
        }
        appRemote = null
        fastPathAppRemote = null
        _isPlaying.value = false
        _positionSeconds.value = 0.0
        _durationSeconds.value = 0.0
        _currentTrackUri.value = null
        lastEndedUri = null
        lastObservedTrackUri = null
        lastAppliedQueueSessionId = null
    }

    /**
     * After authorizeAndPlay, Spotify may already be audible even when App Remote
     * never finished connecting. [stop] alone won't pause in that state —
     * reconnect briefly and pause so preview fallback doesn't leave a second
     * audio engine running.
     */
    suspend fun forcePauseAfterFailedHandoff() {
        clearFastPathPlaybackGuard()
        proactiveReconnectJob?.cancel()
        seekJob?.cancel()
        cancelPendingContinuations()

        if (isConnected) {
            runCatching { pause() }
            stop()
            return
        }

        if (spotifyAuthService.cachedAccessToken() == null && !hasRecentUsage()) {
            _isPlaying.value = false
            return
        }

        runCatching {
            withTimeoutOrNull(4_000L) {
                connect(showAuthView = false)
                pause()
            }
        }.onFailure { error ->
            android.util.Log.w(
                "SpotifyPlayback",
                "forcePauseAfterFailedHandoff failed: ${error.message}",
            )
        }

        // Always tear down — pause may have succeeded even if later steps failed.
        if (isConnected) {
            runCatching { pauseImmediately() }
        }
        stop()
    }

    suspend fun refreshState(timeoutMs: Long = 2000L): PlayerState? {
        val remote = appRemote ?: return null
        if (!remote.isConnected) return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                var finished = false
                fun finish(state: PlayerState? = null, error: Throwable? = null) {
                    if (finished) return
                    finished = true
                    if (!cont.isActive) return
                    if (error != null) {
                        cont.resumeWithException(
                            error as? Exception
                                ?: SpotifyPlaybackError.ApiError(error.message ?: "Spotify request failed"),
                        )
                    } else {
                        cont.resume(state)
                    }
                }
                cont.invokeOnCancellation { finished = true }
                remote.playerApi.getPlayerState().apply {
                    setResultCallback { state ->
                        // A refresh is only "fresh" once its returned state has
                        // been applied. Finishing first lets foreground callers
                        // read the previous track for another event-loop turn.
                        if (state == null) {
                            finish()
                        } else {
                            scope.launch {
                                if (!cont.isActive || appRemote !== remote) return@launch
                                applyPlayerState(state)
                                finish(state)
                            }
                        }
                    }
                    setErrorCallback { error ->
                        finish(
                            error = SpotifyPlaybackError.ApiError(
                                error.message ?: "Couldn't read Spotify player state",
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun cancelSubscription(subscription: Subscription<*>?) {
        runCatching { subscription?.cancel() }
    }

    /**
     * Adds a track or album to the user's Spotify library ("Liked Songs").
     *
     * The Spotify app performs the write over IPC, so this never reaches
     * api.spotify.com and isn't subject to the Web API's development-mode
     * 25-user cap — which is the whole reason this path exists. Requires a
     * live App Remote session; callers park the URI in [SpotifyLibraryQueue]
     * when there isn't one.
     *
     * Unlike [awaitPlayerApiVoid], a missing session throws rather than
     * silently succeeding: the caller has to tell "delivered" from "couldn't
     * deliver" to decide whether to keep the save queued.
     */
    suspend fun addToLibrary(uri: String) {
        val remote = appRemote ?: throw SpotifyPlaybackError.NotConnected()
        if (!remote.isConnected) throw SpotifyPlaybackError.NotConnected()
        val result = remote.userApi.addToLibrary(uri)
        suspendCancellableCoroutine { cont ->
            var finished = false
            fun finish(error: Throwable?) {
                if (finished) return
                finished = true
                if (!cont.isActive) return
                if (error == null) {
                    cont.resume(Unit)
                } else {
                    cont.resumeWithException(
                        error as? Exception ?: SpotifyPlaybackError.ApiError(
                            error.message ?: "Couldn't save to your Spotify library",
                        ),
                    )
                }
            }
            cont.invokeOnCancellation { finished = true }
            result.setResultCallback { finish(null) }
            result.setErrorCallback { error ->
                finish(
                    SpotifyPlaybackError.ApiError(
                        error.message ?: "Couldn't save to your Spotify library",
                    ),
                )
            }
        }
    }

    /**
     * Resume a Spotify [CallResult] at most once, with error handling.
     * Prevents "Already resumed" crashes when the SDK fires duplicate callbacks.
     */
    private suspend fun awaitPlayerApiVoid(
        onSuccess: () -> Unit = {},
        block: (SpotifyAppRemote) -> CallResult<*>?,
    ) {
        val remote = appRemote ?: return
        if (!remote.isConnected) return
        val result = block(remote) ?: return
        suspendCancellableCoroutine { cont ->
            var finished = false
            fun finish(success: Boolean, error: Throwable? = null) {
                if (finished) return
                finished = true
                if (!cont.isActive) return
                when {
                    success -> cont.resume(Unit)
                    error != null -> cont.resumeWithException(
                        error as? Exception
                            ?: SpotifyPlaybackError.ApiError(error.message ?: "Spotify request failed"),
                    )
                }
            }
            cont.invokeOnCancellation { finished = true }
            result.setResultCallback {
                onSuccess()
                finish(success = true)
            }
            result.setErrorCallback { error ->
                finish(
                    success = false,
                    error = SpotifyPlaybackError.ApiError(
                        error.message ?: "Spotify request failed",
                    ),
                )
            }
        }
    }

    private fun shouldResetNativeQueue(queueSessionId: Int?): Boolean {
        if (queueSessionId == null) return true
        val last = lastAppliedQueueSessionId ?: return true
        return queueSessionId != last
    }

    private fun normalizedUri(trackId: String, uri: String?): String {
        val trimmed = uri?.takeIf { it.startsWith("spotify:track:") }
        if (trimmed != null) return trimmed
        val normalized = normalizedSpotifyTrackId(trackId)
        if (normalized.length == 22 &&
            !trackId.startsWith("am:") &&
            !trackId.startsWith("sc:") &&
            !trackId.startsWith("amk:")
        ) {
            return "spotify:track:$normalized"
        }
        return uri.orEmpty()
    }

    private suspend fun withPlayTimeout(
        timeoutMs: Long = PLAY_TIMEOUT_MS,
        block: suspend () -> Unit,
    ) {
        withTimeoutOrNull(timeoutMs) { block() }
            ?: throw SpotifyPlaybackError.ApiError("Timed out connecting to Spotify")
    }

    private fun cancelPendingContinuations() {
        playDeferred?.let { if (it.isActive) it.completeExceptionally(SpotifyPlaybackError.NotConnected()) }
        playDeferred = null
        connectDeferred?.let { if (it.isActive) it.completeExceptionally(SpotifyPlaybackError.NotConnected()) }
        connectDeferred = null
    }

    private fun hasRecentUsage(withinMs: Long = 3_600_000L): Boolean {
        val last = lastAppRemoteUsageMs()
        if (last <= 0L) return false
        return System.currentTimeMillis() - last < withinMs
    }

    /**
     * True after any successful App Remote play in this install (or a live
     * cached token). Not time-windowed — an hour-old grant still lives in
     * Spotify and must keep the silent-first path.
     */
    private fun hasPriorAppRemoteSession(): Boolean {
        if (spotifyAuthService.cachedAccessToken() != null) return true
        return lastAppRemoteUsageMs() > 0L
    }

    private fun lastAppRemoteUsageMs(): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(LAST_USAGE_KEY, 0L)

    private fun clearRecentUsage() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(LAST_USAGE_KEY)
            .apply()
    }

    private fun discardStaleAppRemoteSession() {
        spotifyAuthService.clearAccessToken()
        clearRecentUsage()
        if (appRemote?.isConnected == true) {
            runCatching {
                appRemote?.playerApi?.pause()?.setResultCallback { }
            }
            appRemote?.let { SpotifyAppRemote.disconnect(it) }
        }
        appRemote = null
        fastPathAppRemote = null
        cancelSubscription(playerStateSubscription)
        playerStateSubscription = null
        cancelSubscription(playerContextSubscription)
        playerContextSubscription = null
    }

    private fun markRecentUsage() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(LAST_USAGE_KEY, System.currentTimeMillis())
            .apply()
    }

    private fun scheduleProactiveReconnect() {
        if (proactiveReconnectSuppressed) return
        if (playInFlight) return
        if (!hasRecentUsage() && spotifyAuthService.cachedAccessToken() == null) return
        if (isConnected) return
        val now = System.currentTimeMillis()
        if (now - lastProactiveReconnectAttempt < PROACTIVE_RECONNECT_DEBOUNCE_MS) return
        if (proactiveReconnectJob?.isActive == true) return
        lastProactiveReconnectAttempt = now
        proactiveReconnectJob = scope.launch {
            if (proactiveReconnectSuppressed) return@launch
            runCatching {
                connect(showAuthView = false)
                subscribePlayerState()
                subscribePlayerContext()
                markRecentUsage()
            }
        }
    }
}

/**
 * App Remote `ImageUri.raw` → Spotify CDN HTTPS URL.
 * `spotify:image:<hex>` becomes `https://i.scdn.co/image/<hex>`.
 */
internal fun spotifyImageUriToHttps(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val trimmed = raw.trim()
    if (trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("http://", ignoreCase = true)
    ) {
        return trimmed
    }
    val id = trimmed.removePrefix("spotify:image:").trim()
    if (id.isEmpty() || id == trimmed) return null
    return "https://i.scdn.co/image/$id"
}
