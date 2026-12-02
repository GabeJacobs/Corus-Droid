package fm.corus.android.ui.screens.live

import android.util.Log
import fm.corus.android.service.AnalyticsService
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.room.Room
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.RemoteAudioTrack
import io.livekit.android.AudioOptions
import io.livekit.android.LiveKitOverrides
import io.livekit.android.audio.AudioProcessorOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.participant.Participant
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.nio.ByteBuffer
import livekit.org.webrtc.AudioTrackSink
import android.os.SystemClock
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.log10

internal class LiveVoiceReadinessTimeout : IllegalStateException("Live voice is unavailable.")

internal data class LiveRecording(val bytes: ByteArray, val seconds: Double)

internal const val LiveVoiceMeterSegmentCount = 8

internal fun liveVoiceMeterBars(audioLevel: Float): Int {
    if (!audioLevel.isFinite() || audioLevel <= 0f) return 0
    // Match the iOS display range, from quiet speech at -50 dB to full at -12 dB.
    val decibels = 20f * log10(audioLevel)
    val level = ((decibels + 50f) / 38f).coerceIn(0f, 1f)
    return ceil(level * LiveVoiceMeterSegmentCount).toInt()
}

internal class LiveVoice @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: LiveRepository,
    private val analytics: AnalyticsService,
) {
    private var room: Room? = null
    private var session: String? = null
    private var receivedRemoteMicrophone = false
    private val seenRemoteMicrophoneIDs = mutableSetOf<String>()
    private var scope: CoroutineScope? = null
    private var readinessEnabled = false
    private var audience = emptySet<String>()
    @Volatile private var readinessGate: LiveVoiceReadinessGate? = null
    private var requested = false
    @Volatile private var microphoneDesired = false
    @Volatile private var speechAllowed = false
    private val microphoneMutex = Mutex()
    private var readinessFailed = false
    private val legacySubscriptions = mutableSetOf<String>()
    private var prepareNow: (() -> Unit)? = null
    private var readinessStartedAt = 0L
    private var measuredNonce: String? = null
    private val acknowledgmentsSending = mutableMapOf<String, String>()
    private data class Probe(val sid: String, val track: RemoteAudioTrack, val sink: AudioTrackSink,
                             val signal: LiveVoiceReadinessSignal = LiveVoiceReadinessSignal()) {
        val seconds get() = signal.seconds
    }
    private val probes = mutableMapOf<String, Probe>()
    private val challenges = mutableMapOf<String, Triple<LiveVoiceReadinessMessage, Double, Long>>()


    suspend fun connect(roomId: String, session: String, publish: Boolean) {
        microphoneDesired = publish
        if (!publish) speechAllowed = false
        microphoneMutex.lock()
        try { connectLocked(roomId, session, publish) } finally { microphoneMutex.unlock() }
    }

    private suspend fun connectLocked(roomId: String, session: String, publish: Boolean) {
        if (this.session != session || room == null) {
            disconnect()
            microphoneDesired = publish
            val accessStarted = SystemClock.elapsedRealtime()
            val credentials = repository.voiceToken(roomId, session)
            timing("voice_access", accessStarted)
            val connection = LiveKit.create(context, overrides = LiveKitOverrides(audioOptions = AudioOptions(
                audioProcessorOptions = AudioProcessorOptions(capturePostProcessor = LiveVoiceSpeechGate { speechAllowed }),
            )))
            try {
                room = connection
                this.session = session
                readinessEnabled = (credentials["readinessProtocol"] as? Number)?.toInt() == 1
                check(!readinessEnabled || credentials["audienceIDs"] is List<*>)
                audience = (credentials["audienceIDs"] as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
                if (readinessEnabled) startReadiness(connection, roomId, session)
                val connectedStarted = SystemClock.elapsedRealtime()
                connection.connect(credentials.text("url"), credentials.text("token"))
                timing("livekit_connect", connectedStarted)
                currentCoroutineContext().ensureActive()
                check(room === connection)
            } catch (error: Exception) {
                if (room === connection) disconnect() else connection.release()
                throw error
            }
        }
        val participant = room?.localParticipant ?: return
        if (publish) checkReadiness() else readinessFailed = false
        if (requested == publish && participant.isMicrophoneEnabled == publish) {
            if (readinessEnabled) releaseIfReady() else speechAllowed = publish && microphoneDesired
            return
        }
        requested = publish
        if (!readinessEnabled) {
            speechAllowed = publish && microphoneDesired
            val enabled = participant.setMicrophoneEnabled(publish)
            check(!publish || enabled) { "The microphone could not start." }
        } else if (publish) {
            try {
                // The post-processing gate is already closed before the SDK starts its owned mic.
                val microphoneStarted = SystemClock.elapsedRealtime()
                check(participant.setMicrophoneEnabled(true))
                timing("microphone_start", microphoneStarted)
                val publication = checkNotNull(participant.getTrackPublication(Track.Source.MICROPHONE))
                readinessStartedAt = SystemClock.elapsedRealtime()
                readinessGate = LiveVoiceReadinessGate(session, publication.sid, audience).also {
                    it.legacySubscribed = publication.sid in legacySubscriptions
                }
                releaseIfReady()
                prepareNow?.invoke()
            } catch (error: Exception) {
                requested = false; speechAllowed = false
                withContext(NonCancellable) { participant.setMicrophoneEnabled(false) }
                throw error
            }
        } else {
            speechAllowed = false
            readinessGate = null
            participant.setMicrophoneEnabled(false)
            for (publication in participant.trackPublications.values.toList()) {
                if (publication.source == Track.Source.MICROPHONE) publication.track?.let { participant.unpublishTrack(it) }
            }
            legacySubscriptions.clear()
        }
    }

    fun checkReadiness() {
        if (readinessFailed) throw LiveVoiceReadinessTimeout()
    }

    private fun releaseIfReady() {
        val gate = readinessGate ?: return
        val people = room?.remoteParticipants?.values.orEmpty()
        val connected = people.mapNotNull { it.identity?.value }.toSet()
        gate.allowLegacy(connected,
            people.filter { it.attributes["corus.voiceReadiness"] == "1" }.map { it.identity?.value.orEmpty() }.toSet())
        var outcome = "listener_ready"
        if (microphoneDesired && !readinessFailed && room?.state == Room.State.CONNECTED && !gate.ready) {
            val elapsed = SystemClock.elapsedRealtime() - readinessStartedAt
            if (elapsed >= 5_000 && gate.allowWithoutConnectedAudience(connected)) {
                outcome = "listener_connect_timeout"
            } else if (elapsed >= 6_000) {
                gate.allowAfterReadinessTimeout()
                outcome = "listener_readiness_timeout"
            }
        }
        speechAllowed = microphoneDesired && !readinessFailed && gate.ready
        if (speechAllowed && gate.message.nonce != measuredNonce) {
            measuredNonce = gate.message.nonce
            timing(outcome, readinessStartedAt)
        }
    }

    private fun timing(stage: String, started: Long) {
        val milliseconds = (SystemClock.elapsedRealtime() - started).coerceAtLeast(0)
        analytics.logEvent("live_voice_startup_timing", mapOf("source" to "android", "outcome" to stage, "milliseconds" to milliseconds))
        Log.d("LiveVoiceTiming", "stage=$stage milliseconds=$milliseconds")
    }

    private fun startReadiness(connection: Room, roomId: String, session: String) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { this.scope = it }
        fun message(data: ByteArray): LiveVoiceReadinessMessage? = runCatching {
            if (data.size > 1024) return@runCatching null
            val json = JSONObject(String(data, Charsets.UTF_8))
            LiveVoiceReadinessMessage(json.getString("session"), json.getString("track"), json.getString("nonce"))
        }.getOrNull()
        suspend fun send(value: LiveVoiceReadinessMessage, topic: String, uid: String? = null) {
            val bytes = JSONObject(mapOf("session" to value.session, "track" to value.track, "nonce" to value.nonce)).toString().toByteArray()
            connection.localParticipant.publishData(bytes, topic = topic, identities = uid?.let { listOf(Participant.Identity(it)) })
        }
        prepareNow = {
            val gate = readinessGate
            if (gate != null && !gate.ready) scope.launch {
                if (room !== connection || readinessGate !== gate || gate.ready) return@launch
                try { send(gate.message, "corus.voice.prepare.v1") }
                catch (error: CancellationException) { throw error }
                catch (_: Exception) { /* The periodic retry remains active. */ }
            }
        }
        suspend fun acknowledge(uid: String, message: LiveVoiceReadinessMessage) {
            val pending = challenges[uid] ?: return
            if (room !== connection || pending.first != message) return
            if (SystemClock.elapsedRealtime() - pending.third > 1_000) { challenges.remove(uid); return }
            val probe = probes[uid] ?: return
            val remote = connection.remoteParticipants.values.firstOrNull { it.identity?.value == uid }
            if (probe.sid != message.track || probe.seconds - pending.second < 0.15 || remote?.isMicrophoneEnabled != true ||
                acknowledgmentsSending[uid] == message.nonce) return
            acknowledgmentsSending[uid] = message.nonce
            try { send(message, "corus.voice.ready.v1", uid) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { /* The periodic retry remains active. */ }
            finally { if (acknowledgmentsSending[uid] == message.nonce) acknowledgmentsSending.remove(uid) }
        }
        scope.launch {
            connection.events.collect { event ->
                if (room !== connection) return@collect
                when (event) {
                    is RoomEvent.Reconnecting -> {
                        speechAllowed = false
                        readinessGate?.let {
                            readinessStartedAt = SystemClock.elapsedRealtime()
                            readinessGate = LiveVoiceReadinessGate(session, it.message.track, audience)
                        }
                        challenges.clear(); legacySubscriptions.clear()
                    }
                    is RoomEvent.TrackSubscribed -> {
                        val uid = event.participant.identity?.value ?: return@collect
                        val track = event.track as? RemoteAudioTrack ?: return@collect
                        if (event.publication.source != Track.Source.MICROPHONE) return@collect
                        probes.remove(uid)?.let { it.track.removeSink(it.sink) }
                        lateinit var probe: Probe
                        val sink = object : AudioTrackSink {
                            override fun onData(data: ByteBuffer, bits: Int, rate: Int, channels: Int, frames: Int, timestamp: Long) {
                                if (rate > 0) probe.signal.advance(frames.toDouble() / rate)
                            }
                        }
                        probe = Probe(event.publication.sid, track, sink)
                        probes[uid] = probe; track.addSink(sink)
                    }
                    is RoomEvent.TrackUnsubscribed -> {
                        val uid = event.participant.identity?.value ?: return@collect
                        probes.remove(uid)?.let { it.track.removeSink(it.sink) }; challenges.remove(uid)
                    }
                    is RoomEvent.LocalTrackSubscribed -> {
                        legacySubscriptions.add(event.publication.sid)
                        readinessGate?.takeIf { it.message.track == event.publication.sid }?.legacySubscribed = true
                        releaseIfReady()
                    }
                    is RoomEvent.DataReceived -> {
                        val uid = event.participant?.identity?.value ?: return@collect
                        val value = message(event.data) ?: return@collect
                        if (value.session != session) return@collect
                        if (event.topic == "corus.voice.ready.v1") { readinessGate?.acknowledge(uid, value); releaseIfReady() }
                        else if (event.topic == "corus.voice.prepare.v1") {
                            val probe = probes[uid] ?: return@collect
                            if (probe.sid == value.track) {
                                val previous = challenges[uid]
                                challenges[uid] = Triple(value, if (previous != null && previous.first == value) previous.second else probe.seconds, SystemClock.elapsedRealtime())
                                probe.signal.whenRendered(challenges.getValue(uid).second) {
                                    scope.launch { acknowledge(uid, value) }
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
        // Independent deadline: a slow membership refresh must not hold capture indefinitely.
        scope.launch {
            while (isActive && room === connection) {
                val gate = readinessGate
                var nextCheck = 200L
                if (microphoneDesired && !readinessFailed && gate != null && !gate.ready) {
                    val elapsed = SystemClock.elapsedRealtime() - readinessStartedAt
                    if (elapsed >= 5_000) releaseIfReady()
                    val nextDeadline = when {
                        elapsed < 5_000 -> 5_000L
                        elapsed < 6_000 -> 6_000L
                        else -> 10_000L
                    }
                    if (elapsed < nextDeadline) nextCheck = minOf(nextCheck, nextDeadline - elapsed)
                    if (elapsed >= 10_000 && !gate.ready) {
                        readinessFailed = true
                        speechAllowed = false
                    }
                }
                delay(nextCheck)
            }
        }
        // Refresh membership independently; HTTP must not pause prepare probes/acks.
        scope.launch {
            while (isActive && room === connection) {
                delay(1_000)
                val gate = readinessGate?.takeIf { !it.ready } ?: continue
                try {
                    val data = repository.voiceToken(roomId, session)
                    if (!isActive || room !== connection || readinessGate !== gate) continue
                    check((data["readinessProtocol"] as? Number)?.toInt() == 1 && data["audienceIDs"] is List<*>)
                    audience = (data["audienceIDs"] as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
                    gate.updateAudience(audience)
                    releaseIfReady()
                } catch (error: CancellationException) { throw error }
                catch (_: Exception) { /* The independent deadline can still check LiveKit presence. */ }
            }
        }
        scope.launch {
            var wasReconnecting = false
            while (isActive && room === connection) {
                val now = SystemClock.elapsedRealtime()
                val reconnecting = connection.state == Room.State.RECONNECTING
                if (reconnecting && !wasReconnecting) {
                    speechAllowed = false
                    readinessGate?.let {
                        readinessStartedAt = now
                        readinessGate = LiveVoiceReadinessGate(session, it.message.track, audience)
                    }
                    challenges.clear(); legacySubscriptions.clear()
                }
                if (wasReconnecting && !reconnecting) prepareNow?.invoke()
                wasReconnecting = reconnecting
                val publication = connection.localParticipant.trackPublications.values.firstOrNull { it.source == Track.Source.MICROPHONE }
                if (requested && publication != null && readinessGate?.message?.track != publication.sid) {
                    readinessStartedAt = now
                    readinessGate = LiveVoiceReadinessGate(session, publication.sid, audience).also { it.legacySubscribed = publication.sid in legacySubscriptions }
                    releaseIfReady()
                    prepareNow?.invoke()
                }
                val gate = readinessGate
                if (!readinessFailed && gate != null && !gate.ready) {
                    try {
                        releaseIfReady()
                        if (!gate.ready) send(gate.message, "corus.voice.prepare.v1")
                    } catch (error: CancellationException) { throw error } catch (_: Exception) { /* Stay gated. */ }
                }
                for ((uid, pending) in challenges.toMap()) acknowledge(uid, pending.first)
                delay(200)
            }
        }
    }

    fun isConnected(session: String): Boolean =
        this.session == session && room?.state == Room.State.CONNECTED

    fun isReconnecting(session: String): Boolean =
        this.session == session && room?.state == Room.State.RECONNECTING

    fun hasReceivedRemoteMicrophone(session: String): Boolean =
        this.session == session && receivedRemoteMicrophone

    fun waitingForRemoteMicrophone(session: String): Boolean {
        val connection = room ?: return false
        if (!isConnected(session)) return false
        val microphones = connection.remoteParticipants.values.mapNotNull {
            it.getTrackPublication(Track.Source.MICROPHONE)
        }
        // A room connection can precede microphone publication and subscription.
        // Intentionally muted publications are settled, rather than loading.
        if (microphones.any { !it.muted && it.track != null }) receivedRemoteMicrophone = true
        return !receivedRemoteMicrophone &&
            (seenRemoteMicrophoneIDs.isEmpty() || microphones.any { !it.muted })
    }

    fun holdingTalkPresentation(session: String): Boolean {
        if (!hasReceivedRemoteMicrophone(session) || isReconnecting(session)) return false
        if (!isConnected(session)) return true
        val microphones = room?.remoteParticipants?.values.orEmpty().mapNotNull {
            it.getTrackPublication(Track.Source.MICROPHONE)
        }
        // Keep the established label across mic teardown until the room's Music snapshot.
        // A microphone that is explicitly muted still uses the normal muted presentation.
        return microphones.isEmpty() || microphones.any { !it.muted && it.track == null }
    }

    fun levels(): Map<String, Float> {
        val connection = room ?: return emptyMap()
        val speakers = connection.activeSpeakers + connection.localParticipant
        return speakers.mapNotNull { participant ->
            participant.identity?.value?.let { it to participant.audioLevel.coerceIn(0f, 1f) }
        }.toMap()
    }

    fun mutedRemoteMicrophoneIDs(session: String): Set<String> {
        val connection = room ?: return emptySet()
        if (!isConnected(session)) return emptySet()
        val microphones = connection.remoteParticipants.values.mapNotNull { participant ->
            val uid = participant.identity?.value ?: return@mapNotNull null
            uid to participant.getTrackPublication(Track.Source.MICROPHONE)
        }
        // Readiness-aware publishers remove the muted track but stay in the voice room.
        seenRemoteMicrophoneIDs.retainAll(microphones.map { it.first }.toSet())
        return microphones.filter { (uid, microphone) ->
            if (microphone != null) seenRemoteMicrophoneIDs.add(uid)
            uid in seenRemoteMicrophoneIDs && microphone?.muted != false
        }.map { it.first }.toSet()
    }

    fun unmutedMicrophoneIDs(session: String): Set<String> {
        val connection = room ?: return emptySet()
        if (this.session != session || connection.state != Room.State.CONNECTED) return emptySet()
        return (connection.remoteParticipants.values + connection.localParticipant)
            .filter { it.isMicrophoneEnabled && (it !== connection.localParticipant || !readinessEnabled || (microphoneDesired && readinessGate?.ready == true)) }
            .mapNotNull { it.identity?.value }
            .toSet()
    }

    fun disconnect() {
        microphoneDesired = false; speechAllowed = false
        scope?.cancel(); scope = null; prepareNow = null
        acknowledgmentsSending.clear()
        readinessGate = null; requested = false; readinessFailed = false; readinessEnabled = false
        for (probe in probes.values) probe.track.removeSink(probe.sink)
        probes.clear(); challenges.clear(); legacySubscriptions.clear(); audience = emptySet()
        receivedRemoteMicrophone = false
        seenRemoteMicrophoneIDs.clear()
        room?.disconnect()
        room?.release()
        room = null
        session = null
    }
}
