"""Compile and execute the actual Talk card status branches."""
from pathlib import Path
import os
import subprocess
import tempfile

source = (Path(__file__).resolve().parents[1] / "app/src/main/java/fm/corus/android/ui/screens/live/LiveRoomScreen.kt").read_text()
effect = source[source.index("internal fun LiveMicrophoneScreenAwake"):source.index("private fun liveMicrophoneIsOn(")]
readiness = source[source.index("private fun liveMicrophoneIsOn("):source.index("private fun liveAudibleDJs(")]
helper = source[source.index("internal fun liveMutedHostHandle("):source.index("@Composable\ninternal fun liveTalkStatus(")].replace("LiveRoom", "Room").replace("LiveUiState", "State")
card = source[source.index("internal fun liveTalkStatus("):]
selection = card[card.index("    val canUseMic"):card.index("    return when")]
status = card[card.index("when {"):card.index("\n}\n\n@Composable")].strip().removesuffix(",")
harness = """
object R { object string {
const val live_audio_muted = "Muted"
const val live_djs_talking = "DJs talking"
const val live_dj_is_talking = "%s is talking"
const val live_mic_is_muted = "Mic is muted"
const val live_connecting_audio = "Connecting live audio…"
const val live_connecting_microphone = "Connecting live audio…"
const val live_couldnt_connect_to_live_voice = "Couldn’t connect live audio"
} }
object CorusStrings {
const val live_connecting_audio = "Connecting live audio…"
const val corus_live_mic_is_on = "Mic is on"
const val live_host_is_muted = "%s is muted"
}
fun stringResource(value: String, vararg args: Any) = value.format(*args)
data class Person(val uid: String) { companion object { fun parse(person: Person) = person } }
typealias LivePerson = Person
data class State(val hosting: Boolean = false, val dj: Person? = null,
 val resumingHostMusic: Boolean = false, val hostTalkStarting: Boolean = false, val micEnabled: Boolean = false, val uid: String = "gabe", val muted: Boolean = false,
 val voiceConnected: Boolean = false, val voiceFailed: Boolean = false,
 val voiceReconnecting: Boolean = false, val hasReceivedRemoteMicrophone: Boolean = false,
 val holdingTalkPresentation: Boolean = false, val lastTalkSpeakerUid: String? = null,
 val waitingForRemoteMicrophone: Boolean = false,
 val mutedRemoteMicrophoneIDs: Set<String> = emptySet(),
 val unmutedMicrophoneIDs: Set<String> = emptySet())
object LocalView { val current = View() }
class View { var keepScreenOn = false }
var cleanup: (() -> Unit)? = null
fun LifecycleResumeEffect(view: View, room: String, block: () -> Unit) = block()
fun onPauseOrDispose(action: () -> Unit) { cleanup = action }
class Room {
 val id = "room"
 val host = Person("clifton")
 val djs = listOf(Person("anotherDJ"), Person("thirdDJ"))
 val talkSpeakerUid = "clifton"
 val voiceMode = "talk"
 fun djHandle(uid: String) = "@" + uid
}
""" + effect.replace("LiveRoom", "Room").replace("LiveUiState", "State") + readiness.replace("LiveUiState", "State") + helper + """
fun label(state: State, audibleDJs: List<Person> = emptyList()) = presentation(state, audibleDJs).label
private fun presentation(state: State, audibleDJs: List<Person> = emptyList()): LiveTalkStatus {
 val room = Room()
""" + selection + "return " + status + """
}
fun main() {
 check(label(State(hosting = true, hostTalkStarting = true, voiceConnected = true)) == "Connecting live audio…") { "Pending Talk command must not flash Mic is muted" }
 val requested = State(hosting = true, micEnabled = true)
 check(label(requested) == "Connecting live audio…") { "Microphone intent must not announce a live microphone" }
 check(label(requested.copy(voiceConnected = true)) == "Connecting live audio…") { "Room connection alone does not prove microphone publication" }
 val published = requested.copy(voiceConnected = true, unmutedMicrophoneIDs = setOf("gabe"))
 check(label(published) == "Mic is on")
 check(liveKeepScreenAwake("talk", published))
 check(!liveKeepScreenAwake("music", published))
 check(!liveKeepScreenAwake("talk", published.copy(voiceConnected = false)))
 check(!liveKeepScreenAwake("talk", published.copy(voiceReconnecting = true)))
 check(!liveKeepScreenAwake("talk", published.copy(hosting = false)))
 check(!liveKeepScreenAwake("talk", published.copy(micEnabled = false)))
 for (previous in listOf(false, true)) {
    LocalView.current.keepScreenOn = previous
    LiveMicrophoneScreenAwake(Room(), published)
    check(LocalView.current.keepScreenOn)
    checkNotNull(cleanup).invoke()
    check(LocalView.current.keepScreenOn == previous)
    cleanup = null
    LiveMicrophoneScreenAwake(Room(), published.copy(micEnabled = false))
    check(cleanup == null && LocalView.current.keepScreenOn == previous)
 }
 check(!liveCanQuickUnmute(published))
 val awake = published.copy(micEnabled = false)
 check(liveCanQuickUnmute(awake))
 check(!liveCanQuickUnmute(awake.copy(resumingHostMusic = true)))
 check(liveCanQuickUnmute(awake.copy(hosting = false, dj = Person("gabe"))))
 check(!liveCanQuickUnmute(awake.copy(hosting = false)))
 check(!liveCanQuickUnmute(awake.copy(voiceReconnecting = true)))
 check(!liveCanQuickUnmute(awake.copy(voiceConnected = false)))
 check(!liveCanQuickUnmute(awake.copy(hostTalkStarting = true)))
 check(label(published.copy(micEnabled = false)) == "Mic is muted")
 check(label(published.copy(voiceConnected = false)) == "Connecting live audio…")
 check(label(requested.copy(voiceFailed = true)) == "Couldn’t connect live audio")
 check(label(requested.copy(muted = true)) == "Muted")
 check(label(State(dj = Person("gabe"), micEnabled = true)) == "Connecting live audio…")
 check(label(State()) == "Connecting live audio…") { "Connecting listener announced the DJ as talking" }
 check(label(State(voiceConnected = true, waitingForRemoteMicrophone = true)) == "Connecting live audio…") {
  "Joining the room must not end Connecting while the remote microphone is still starting"
 }
 check(label(State(voiceConnected = true)) == "")
 val hostMuted = State(voiceConnected = true, mutedRemoteMicrophoneIDs = setOf("clifton"))
 check(label(hostMuted) == "@clifton is muted") { "An observed host mute has a named listener status" }
 check(label(hostMuted.copy(unmutedMicrophoneIDs = setOf("anotherDJ"))) == "@anotherDJ is talking")
 check(label(State(hasReceivedRemoteMicrophone = true, holdingTalkPresentation = true, lastTalkSpeakerUid = "clifton")) == "@clifton is talking") {
  "Microphone shutdown must keep the Talk label until the room switches directly to its song"
 }
 check(label(State(hasReceivedRemoteMicrophone = true)) == "") { "Talk ending must not flash Connecting" }
 check(label(State(hasReceivedRemoteMicrophone = true, voiceReconnecting = true)) == "Connecting live audio…")
 check(label(State(voiceConnected = true, unmutedMicrophoneIDs = setOf("clifton"))) == "@clifton is talking")
 val silent = State(voiceConnected = true, hasReceivedRemoteMicrophone = true, unmutedMicrophoneIDs = setOf("anotherDJ"))
 val mutedDJ = silent.copy(dj = Person("gabe"), micEnabled = false)
 check(presentation(mutedDJ) == LiveTalkStatus("@anotherDJ is talking", false))
 check(presentation(mutedDJ.copy(unmutedMicrophoneIDs = emptySet())).mutedIcon)
 check(presentation(hostMuted).mutedIcon)
 check(label(silent) == "@anotherDJ is talking") { "Silent open mic must identify any DJ, not just the initiator" }
 val multiple = silent.copy(unmutedMicrophoneIDs = setOf("clifton", "anotherDJ", "thirdDJ"))
 check(!presentation(multiple.copy(hosting = true)).mutedIcon)
 check(label(multiple) == "DJs talking") { "Multiple silent open mics must keep the group label" }
 check(label(multiple, listOf(Person("anotherDJ"))) == "DJs talking") {
  "A pause from one DJ must not replace the group label"
 }
 check(label(silent, listOf(Person("anotherDJ"))) == "@anotherDJ is talking")
 check(label(multiple, listOf(Person("clifton"), Person("anotherDJ"), Person("thirdDJ"))) == "DJs talking")
 check(label(silent.copy(unmutedMicrophoneIDs = setOf("gabe", "outsider"))) == "")
 check(label(multiple.copy(muted = true)) == "Muted")
 check(label(multiple.copy(voiceReconnecting = true)) == "Connecting live audio…")
 check(label(State(muted = true)) == "Muted")
 check(label(State(voiceFailed = true)) == "Couldn’t connect live audio")
 println("PASS: Android Talk status waits for audio")
}
"""
with tempfile.TemporaryDirectory() as folder:
 path = Path(folder) / "Talk.kt"
 path.write_text(harness)
 binary = Path(folder) / "talk.jar"
 env = dict(os.environ, JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home")
 compiler = "/Applications/Android Studio.app/Contents/plugins/Kotlin/kotlinc/bin/kotlinc"
 subprocess.run(["bash", compiler, str(path), "-include-runtime", "-d", str(binary)], check=True, env=env)
 subprocess.run([env["JAVA_HOME"] + "/bin/java", "-jar", str(binary)], check=True)
