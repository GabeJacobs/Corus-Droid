package fm.corus.android.ui.screens.messaging

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Popup
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.firebase.functions.FirebaseFunctions
import fm.corus.android.data.model.CymbalMessage
import fm.corus.android.ui.theme.CorusColors
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

private fun clock(ms: Int) = "%d:%02d".format(ms/60000, ms/1000%60)
private fun Context.notice(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

private class VoiceFocus(context: Context, interrupt: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setOnAudioFocusChangeListener { if (it < 0) interrupt() }.build()
    fun take() = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    fun release() { audio.abandonAudioFocusRequest(request) }
}

@Composable
fun VoiceRecorderButton(send: suspend (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<File?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var preview by remember { mutableStateOf<MediaPlayer?>(null) }
    var locked by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    val focus = remember { VoiceFocus(context) {
        preview?.pause()
        if (recorder != null && !paused) {
            runCatching { recorder?.pause() }
            paused = true
            locked = true
        }
    } }
    fun clear() {
        preview?.release()
        preview = null
        recorder?.release()
        recorder = null
        file?.delete()
        file = null
        focus.release()
        sending = false
    }
    fun finish() {
        val current = recorder ?: return
        recorder = null
        locked = true
        try { current.stop() } catch (_: RuntimeException) {
            clear()
            context.notice("Record a longer message")
        } finally { current.release(); focus.release() }
    }
    fun submit() {
        finish()
        val clip = file ?: return
        if (sending) return
        preview?.release()
        preview = null
        sending = true
        scope.launch {
            try {
                val audio = withContext(Dispatchers.IO) { Base64.encodeToString(clip.readBytes(), Base64.NO_WRAP) }
                send(audio, clip.nameWithoutExtension)
                clear()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { sending = false; context.notice("Couldn't send. Try again.") }
        }
    }
    fun start(handsFree: Boolean) {
        if (file != null) return
        locked = handsFree
        paused = false
        elapsed = 0
        try {
            check(focus.take())
            val clip = File(context.cacheDir, "${UUID.randomUUID()}.m4a")
            file = clip
            @Suppress("DEPRECATION")
            val mic = MediaRecorder()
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
        } catch (_: Exception) { clear(); context.notice("Couldn't start recording") }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) start(true) else context.notice("Allow microphone access to record")
    }
    LaunchedEffect(recorder,paused) {
        if (recorder == null || paused) return@LaunchedEffect
        val origin = android.os.SystemClock.elapsedRealtime() - elapsed
        while (recorder != null && !paused) {
            delay(80)
            elapsed = (android.os.SystemClock.elapsedRealtime()-origin).toInt()
            if (elapsed >= 600000) finish()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { finish(); preview?.pause() }
    DisposableEffect(Unit) { onDispose { clear() } }
    Box(Modifier.size(48.dp),contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Mic, "Record voice message", tint = CorusColors.Accent,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    if (file != null) return@awaitEachGesture
                    if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        permission.launch(Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                    }
                    start(false)
                    while (recorder != null && !locked) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) { clear(); break }
                        val delta = change.position - down.position
                        change.consume()
                        when {
                            delta.x < -75.dp.toPx() -> clear()
                            delta.y < -55.dp.toPx() -> locked = true
                            !change.pressed -> if (elapsed < 400) locked = true else submit()
                        }
                    }
                }
            }.padding(11.dp))
        if (file != null) {
            Popup(alignment = Alignment.CenterEnd) {
            Surface(shape=CircleShape, tonalElevation=6.dp) {
                Row(verticalAlignment=Alignment.CenterVertically, modifier=Modifier.padding(horizontal=8.dp).height(48.dp)) {
                    if (sending) CircularProgressIndicator(Modifier.size(24.dp))
                    else {
                        IconButton(onClick={clear()}) { Icon(Icons.Default.Delete,"Discard") }
                        Text(clock(elapsed))
                        if (!locked) Text("  ← Cancel   ↑ Lock")
                        else {
                            if (recorder != null) {
                                IconButton(onClick={
                                    runCatching {
                                        if (paused) { check(focus.take()); recorder?.resume() } else recorder?.pause()
                                        paused = !paused
                                    }.onFailure { finish() }
                                }) { Icon(if (paused) Icons.Default.Mic else Icons.Default.Pause,"Pause or resume") }
                                IconButton(onClick={finish()}) { Icon(Icons.Default.Stop,"Finish") }
                            } else {
                                IconButton(onClick={
                                    if (preview != null) { preview?.release(); preview = null }
                                    else runCatching {
                                        preview = MediaPlayer.create(context,android.net.Uri.fromFile(file!!))
                                        preview?.setOnCompletionListener { it.release(); preview = null }
                                        preview?.start()
                                    }.onFailure { context.notice("Preview unavailable") }
                                }) { Icon(if (preview == null) Icons.Default.PlayArrow else Icons.Default.Stop,"Preview") }
                            }
                            IconButton(onClick={submit()}) { Icon(Icons.AutoMirrored.Filled.Send,"Send", tint=CorusColors.Accent) }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun VoiceMessagePlayer(message: CymbalMessage) = key(message.threadId,message.id) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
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
    Row(verticalAlignment=Alignment.CenterVertically) {
        IconButton(enabled=!loading,onClick={
            if (playing) { player?.pause(); playing=false; focus.release() }
            else scope.launch {
                loading=true
                try {
                    if (player == null) {
                        val result = FirebaseFunctions.getInstance().getHttpsCallable("readMessageVoice")
                            .call(mapOf("threadId" to message.threadId,"messageId" to message.id)).await().getData() as Map<*,*>
                        val tmp = File.createTempFile("voice",".m4a",context.cacheDir)
                        try {
                            withContext(Dispatchers.IO) { tmp.writeBytes(Base64.decode(result["audio"] as String,Base64.DEFAULT)) }
                            player = MediaPlayer.create(context,android.net.Uri.fromFile(tmp)) ?: error("Invalid audio")
                        } finally { tmp.delete() }
                        player?.setOnCompletionListener { playing=false; position=0; focus.release() }
                    }
                    check(focus.take())
                    player?.seekTo(position)
                    player?.start()
                    player?.let { it.playbackParams = it.playbackParams.setSpeed(speed) }
                    playing=true
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { focus.release(); context.notice("Couldn't play voice message") }
                finally { loading=false }
            }
        }) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp))
            else Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,"Play or pause")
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
        TextButton(onClick={
            speed = if (speed>=2f) 1f else speed+0.5f
            if (playing) player?.let { it.playbackParams=it.playbackParams.setSpeed(speed) }
        }) { Text("${speed.toString().removeSuffix(".0")}×",color=color) }
    }
}
