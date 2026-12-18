package fm.corus.android.ui.screens.messaging

import fm.corus.android.localization.CorusStrings
import fm.corus.android.service.AnalyticsService
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.functions.FirebaseFunctions
import fm.corus.android.data.model.CymbalMessage
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import java.io.File
import java.util.UUID
import kotlin.math.log10
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

private fun clock(ms: Int) = "%d:%02d".format(ms/60000, ms/1000%60)
private fun Context.notice(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

private class VoiceFocus(context: Context, var interrupt: () -> Unit = {}) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setOnAudioFocusChangeListener { if (it < 0) interrupt() }.build()
    fun take() = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    fun release() { audio.abandonAudioFocusRequest(request) }
}

private const val VOICE_LIMIT_MS = 600_000

@Composable
internal fun VoiceRecorderBar(analytics: AnalyticsService, onDismiss: () -> Unit, send: suspend (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestSend by rememberUpdatedState(send)
    val levels = remember { mutableStateListOf<Float>() }
    val takes = remember { mutableListOf<File>() }
    val folder = remember { File(context.cacheDir, "dm-voice-" + UUID.randomUUID()) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var currentTake by remember { mutableStateOf<File?>(null) }
    var composed by remember { mutableStateOf<File?>(null) }
    var preview by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableIntStateOf(0) }
    var completed by remember { mutableIntStateOf(0) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var preparing by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var operation by remember { mutableStateOf<Job?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focus = remember { VoiceFocus(context) }
    fun stopPreview() {
        if (playing) {
            preview?.pause()
            playing = false
            focus.release()
        }
    }
    fun finishTake(): Boolean {
        val mic = recorder ?: return takes.isNotEmpty()
        val clip = checkNotNull(currentTake)
        recorder = null
        currentTake = null
        val duration = (SystemClock.elapsedRealtime() - startedAt).toInt()
        try {
            mic.stop()
            check(clip.length() > 0)
        } catch (_: RuntimeException) {
            clip.delete()
            elapsed = completed
            if (takes.isEmpty()) onDismiss()
            analytics.logEvent("dm_voice_error", mapOf("stage" to "record"))
            context.notice(context.getString(if (takes.isEmpty()) CorusStrings.dm_voice_empty else CorusStrings.dm_voice_part_error))
            return false
        } finally {
            mic.release()
            focus.release()
        }
        takes.add(clip)
        completed = (completed + duration).coerceAtMost(VOICE_LIMIT_MS)
        elapsed = completed
        composed?.takeUnless { it in takes }?.delete()
        composed = null
        position = 0
        return true
    }
    fun startTake() {
        if (recorder != null || completed >= VOICE_LIMIT_MS || sending || preparing) return
        stopPreview()
        preview?.release()
        preview = null
        try {
            check(focus.take())
            check(folder.isDirectory || folder.mkdirs())
            val clip = File(folder, "${UUID.randomUUID()}.m4a")
            currentTake = clip
            @Suppress("DEPRECATION")
            val mic = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            recorder = mic
            mic.setAudioSource(MediaRecorder.AudioSource.MIC)
            mic.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mic.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mic.setAudioChannels(1)
            mic.setAudioSamplingRate(24000)
            mic.setAudioEncodingBitRate(32000)
            mic.setOutputFile(clip.absolutePath)
            mic.prepare()
            mic.start()
            if (takes.isEmpty()) analytics.logEvent("dm_voice_recording_started")
            startedAt = SystemClock.elapsedRealtime()
        } catch (_: Exception) {
            recorder?.release()
            recorder = null
            currentTake?.delete()
            currentTake = null
            focus.release()
            if (takes.isEmpty()) onDismiss()
            analytics.logEvent("dm_voice_error", mapOf("stage" to "start"))
            context.notice(context.getString(CorusStrings.dm_voice_start_error))
        }
    }
    fun interrupt() {
        if (preparing) {
            operation?.cancel()
            preparing = false
        }
        stopPreview()
        if (recorder != null) finishTake()
    }
    fun useRecording(sendNow: Boolean) {
        if (sending || preparing || !finishTake()) return
        if (playing) {
            stopPreview()
            if (!sendNow) return
        }
        val files = takes.toList()
        val existing = composed
        if (sendNow) sending = true else preparing = true
        operation = scope.launch {
            try {
                val clip = existing ?: withContext(Dispatchers.IO) {
                    joinVoiceTakes(files, File(folder, "preview-${UUID.randomUUID()}.m4a"))
                }.also { composed = it }
                if (sendNow) {
                    val encoded = withContext(Dispatchers.IO) { Base64.encodeToString(clip.readBytes(), Base64.NO_WRAP) }
                    // A retry reuses the same ID. Appending a new take creates a new message.
                    latestSend(encoded, files.last().nameWithoutExtension)
                    onDismiss()
                } else {
                    val player = preview ?: checkNotNull(MediaPlayer.create(context, Uri.fromFile(clip))).also {
                        preview = it
                        it.setOnCompletionListener {
                            position = 0
                            playing = false
                            focus.release()
                        }
                    }
                    check(focus.take())
                    if (position >= elapsed) position = 0
                    player.seekTo(position)
                    player.start()
                    playing = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                focus.release()
                preview?.release()
                preview = null
                analytics.logEvent("dm_voice_error", mapOf("stage" to if (sendNow) "send" else "preview"))
                context.notice(context.getString(if (sendNow) CorusStrings.dm_voice_send_error else CorusStrings.dm_voice_preview_error))
            } finally {
                if (isActive) {
                    preparing = false
                    sending = false
                }
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startTake()
        else {
            if (!allowed) {
                analytics.logEvent("dm_voice_error", mapOf("stage" to "permission"))
                context.notice(context.getString(CorusStrings.dm_voice_permission))
            }
            onDismiss()
        }
    }
    LaunchedEffect(Unit) {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startTake()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(recorder) {
        val mic = recorder ?: return@LaunchedEffect
        while (recorder === mic) {
            delay(65)
            if (recorder !== mic) break
            elapsed = (completed + (SystemClock.elapsedRealtime() - startedAt).toInt()).coerceAtMost(VOICE_LIMIT_MS)
            val amplitude = runCatching { mic.maxAmplitude }.getOrDefault(0)
            val db = 20f * log10(amplitude.coerceAtLeast(1) / 32768f)
            levels.add(((db + 52f) / 52f).coerceIn(0f, 1f))
            if (elapsed >= VOICE_LIMIT_MS) finishTake()
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            position = preview?.currentPosition?.coerceIn(0, elapsed) ?: 0
            delay(65)
        }
    }
    SideEffect { focus.interrupt = ::interrupt }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { interrupt() }
    DisposableEffect(Unit) {
        onDispose {
            focus.interrupt = {}
            operation?.cancel()
            recorder?.release()
            recorder = null
            preview?.release()
            preview = null
            focus.release()
            folder.deleteRecursively()
        }
    }
    fun discard() {
        if (recorder != null || takes.isNotEmpty()) analytics.logEvent("dm_voice_discarded")
        onDismiss()
    }
    BackHandler { if (!sending) discard() }
    VoiceRecordingControls(
        levels = levels, elapsed = elapsed, reviewing = recorder == null && completed > 0,
        playing = playing, position = position, preparing = preparing || (recorder == null && completed == 0),
        sending = sending, onDiscard = ::discard,
        onToggleRecording = { if (recorder != null) finishTake() else startTake() },
        onPreview = { useRecording(false) },
        onSeek = { position = it; preview?.seekTo(it) },
        onSend = { useRecording(true) },
    )
}

@Composable
internal fun VoiceRecordingControls(
    levels: List<Float>,
    elapsed: Int,
    reviewing: Boolean,
    playing: Boolean,
    position: Int,
    preparing: Boolean,
    sending: Boolean,
    onDiscard: () -> Unit,
    onToggleRecording: () -> Unit,
    onPreview: () -> Unit,
    onSeek: (Int) -> Unit,
    onSend: () -> Unit,
) {
    val context = LocalContext.current
    val busy = sending || preparing
    val red = Color(0xFFFF3344)
    val timer = CorusFont.body.copy(fontSize = 20.sp, fontFeatureSettings = "tnum")
    Column(
        modifier = Modifier.fillMaxWidth().background(CorusColors.Background)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(
                if (reviewing) Modifier.background(CorusColors.CardBackground, CircleShape)
                    .border(1.dp, CorusColors.Divider, CircleShape).padding(start = 2.dp, end = 14.dp)
                else Modifier.padding(horizontal = 4.dp)
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (reviewing) {
                IconButton(onClick = onPreview, enabled = !busy) {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (playing) context.getString(CorusStrings.dm_voice_preview_pause) else context.getString(CorusStrings.dm_voice_preview_play),
                        tint = CorusColors.Secondary, modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                Text(clock(elapsed), style = timer, color = CorusColors.Text)
                Spacer(Modifier.width(14.dp))
            }
            val fraction = position.toFloat() / elapsed.coerceAtLeast(1)
            val waveform = if (reviewing) CorusColors.Tertiary else CorusColors.Secondary
            val seek = if (!reviewing || busy) Modifier else Modifier
                .progressSemantics(fraction)
                .semantics {
                    contentDescription = context.getString(CorusStrings.dm_voice_position)
                    setProgress { onSeek((it.coerceIn(0f, 1f) * elapsed).toInt()); true }
                }
                .pointerInput(elapsed) {
                    val inset = 6.dp.toPx()
                    awaitEachGesture {
                        var change = awaitFirstDown()
                        while (true) {
                            val ratio = (change.position.x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)
                            onSeek((ratio.coerceIn(0f, 1f) * elapsed).toInt())
                            change.consume()
                            if (!change.pressed) break
                            change = awaitPointerEvent().changes.firstOrNull { it.id == change.id } ?: break
                        }
                    }
                }
            Canvas(Modifier.weight(1f).height(48.dp).then(seek)) {
                val count = (size.width / 4.3.dp.toPx()).toInt().coerceAtLeast(1)
                val step = size.width / count
                val radius = 6.dp.toPx()
                val cursor = radius + (size.width - 2 * radius) * fraction
                val samples = levels.size
                for (i in 0 until count) {
                    val peak = if (reviewing) {
                        val start = samples * i / count
                        val end = (samples * (i + 1) / count).coerceAtLeast(start + 1).coerceAtMost(samples)
                        var max = 0f
                        for (j in start until end) max = maxOf(max, levels[j])
                        max
                    } else levels.getOrNull(samples - count + i) ?: 0f
                    val x = step * (i + .5f)
                    val h = peak * 10.8.dp.toPx()
                    drawLine(
                        if (reviewing && x < cursor) CorusColors.Accent else waveform,
                        Offset(x, center.y - h), Offset(x, center.y + h),
                        2.4.dp.toPx(), StrokeCap.Round,
                    )
                }
                if (reviewing) drawCircle(CorusColors.Accent, radius, Offset(cursor, center.y))
            }
            if (reviewing) {
                Spacer(Modifier.width(12.dp))
                Text(clock(if (position > 0) position else elapsed), style = timer, color = CorusColors.Text)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDiscard, enabled = !sending) {
                Icon(Icons.Outlined.Delete, context.getString(CorusStrings.dm_voice_discard), tint = CorusColors.Text, modifier = Modifier.size(26.dp))
            }
            IconButton(onClick = onToggleRecording, enabled = !busy && (!reviewing || elapsed < VOICE_LIMIT_MS)) {
                if (preparing && !reviewing) CircularProgressIndicator(Modifier.size(22.dp))
                else Icon(
                    if (reviewing) Icons.Outlined.Mic else Icons.Outlined.PauseCircle,
                    if (reviewing) context.getString(CorusStrings.dm_voice_resume) else context.getString(CorusStrings.dm_voice_pause),
                    tint = if (reviewing && elapsed >= VOICE_LIMIT_MS) CorusColors.Tertiary else red,
                    modifier = Modifier.size(32.dp),
                )
            }
            IconButton(onClick = onSend, enabled = !busy && elapsed >= 300) {
                Box(
                    Modifier.size(29.dp).background(CorusColors.Accent.copy(alpha = if (elapsed < 300) .45f else 1f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    else Icon(Icons.Filled.ArrowUpward, context.getString(CorusStrings.dm_voice_send), Modifier.size(20.dp), tint = Color.White)
                }
            }
        }
    }
}

private suspend fun readVoiceAudio(message: CymbalMessage): String {
    val result = FirebaseFunctions.getInstance().getHttpsCallable("readMessageVoice")
        .call(mapOf("threadId" to message.threadId, "messageId" to message.id)).await().getData() as Map<*, *>
    return result["audio"] as String
}

@Composable
fun VoiceMessagePlayer(message: CymbalMessage, analytics: AnalyticsService? = null, readAudio: suspend (CymbalMessage) -> String = ::readVoiceAudio) = key(message.threadId,message.id) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    val focus = remember { VoiceFocus(context) { player?.pause(); playing=false } }
    val duration = (message.mediaDurationMs ?: 1).coerceAtLeast(1)
    val color = LocalContentColor.current
    DisposableEffect(Unit) { onDispose { player?.release(); player=null; focus.release() } }
    LaunchedEffect(playing) {
        while (playing) { position = player?.currentPosition ?: 0; delay(100) }
    }
    fun togglePlayback() {
        if (loading) return
        if (playing) {
            player?.pause()
            playing = false
            focus.release()
            return
        }
        loading = true
        failed = false
        scope.launch {
            try {
                if (player == null) {
                    val encoded = readAudio(message)
                    val tmp = File.createTempFile("voice", ".m4a", context.cacheDir)
                    try {
                        withContext(Dispatchers.IO) { tmp.writeBytes(Base64.decode(encoded, Base64.DEFAULT)) }
                        player = MediaPlayer.create(context, Uri.fromFile(tmp)) ?: error("Invalid audio")
                    } finally { tmp.delete() }
                    player?.setOnCompletionListener {
                        playing = false
                        position = 0
                        focus.release()
                    }
                }
                val audio = checkNotNull(player)
                check(focus.take())
                audio.seekTo(position)
                audio.start()
                audio.playbackParams = audio.playbackParams.setSpeed(speed)
                analytics?.logEvent("dm_voice_played")
                playing = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                player?.release()
                player = null
                focus.release()
                analytics?.logEvent("dm_voice_error", mapOf("stage" to "playback"))
                failed = true
                context.notice(context.getString(CorusStrings.dm_voice_play_error))
            } finally {
                loading = false
            }
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        // Keep a single hit target and switch the glyph without fades or a pressed overlay.
        Box(
            modifier = Modifier.size(48.dp).semantics {
                if (loading) contentDescription = context.getString(CorusStrings.dm_voice_loading)
            }.clickable(
                enabled = !loading,
                role = Role.Button,
                indication = null,
                interactionSource = null,
                onClick = ::togglePlayback,
            ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).clearAndSetSemantics { },
                    color = color,
                    strokeWidth = 2.dp,
                )
                failed -> Icon(Icons.Default.Refresh, context.getString(CorusStrings.dm_voice_retry), tint = color)
                playing -> Icon(Icons.Default.Pause, context.getString(CorusStrings.dm_voice_play_pause), tint = color)
                else -> Icon(Icons.Default.PlayArrow, context.getString(CorusStrings.dm_voice_play), tint = color)
            }
        }
        Column {
            Canvas(Modifier.width(120.dp).height(25.dp).pointerInput(duration) {
                awaitEachGesture {
                    var event = awaitFirstDown()
                    while (true) {
                        position = (event.position.x / size.width * duration).toInt().coerceIn(0,duration)
                        player?.seekTo(position)
                        event.consume()
                        if (!event.pressed) break
                        event = awaitPointerEvent().changes.first()
                    }
                }
            }) {
                val peaks = message.voicePeaks.orEmpty()
                val step = size.width / peaks.length.coerceAtLeast(1)
                peaks.forEachIndexed { i,c ->
                    val h = (3+(c.digitToIntOrNull(16) ?: 0))*size.height/40
                    val x = step*(i+0.5f)
                    drawLine(color.copy(alpha=if (x < size.width*position/duration) 1f else .45f),
                        Offset(x,center.y-h),Offset(x,center.y+h),step*.65f)
                }
            }
            Text(clock(if (position>0) position else duration), style=MaterialTheme.typography.labelSmall)
        }
        TextButton(modifier = Modifier.semantics {
            contentDescription = context.getString(CorusStrings.dm_voice_speed)
        }, onClick={
            speed = if (speed>=2f) 1f else speed+0.5f
            analytics?.logEvent("dm_voice_speed_changed", mapOf("speed" to speed.toDouble()))
            if (playing) player?.let { it.playbackParams=it.playbackParams.setSpeed(speed) }
        }) { Text("${speed.toString().removeSuffix(".0")}×",color=color) }
    }
}
