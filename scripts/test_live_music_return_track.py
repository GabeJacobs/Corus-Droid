"""Run the card's real track binding for pending Talk-to-Music returns."""
from pathlib import Path
import os
import re
import subprocess
import tempfile
root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/java/fm/corus/android/ui/screens/live/LiveRoomScreen.kt').read_text()
card = source[source.index('private fun RoomPlayerCard('):source.index('private fun RoomConnectMusicCard(')]
selection = re.search(r'    val track = (.*)', card).group(1)
models = (root / 'app/src/main/java/fm/corus/android/ui/screens/live/LiveModels.kt').read_text()
helper = re.search(r'    val musicReturnTrack get\(\) = (.*)', models)
helper = helper.group(0) if helper else ''
harness = '''
data class Track(val id: String)
data class Room(val current: Track? = Track("old"), val nextTrack: Track? = Track("next"), val demoAwaitingMusic: Boolean = false) {
''' + helper + '''
}
fun displayed(room: Room, resumingMusic: Boolean): Track? = ''' + selection + '''
fun main() {
 check(displayed(Room(), true)?.id == "next") { "Talk return must preview the upcoming song, not the outgoing song" }
 check(displayed(Room(), false)?.id == "old")
 check(displayed(Room(nextTrack = Track("guest")), true)?.id == "guest")
 check(displayed(Room(nextTrack = null), true) == null)
 check(displayed(Room(demoAwaitingMusic = true), true)?.id == "old")
 println("PASS: Android Talk return selects upcoming, guest, empty, and demo tracks")
}
'''
with tempfile.TemporaryDirectory() as folder:
 path = Path(folder) / 'Return.kt'
 path.write_text(harness)
 binary = Path(folder) / 'return.jar'
 env = dict(os.environ, JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home')
 compiler = '/Applications/Android Studio.app/Contents/plugins/Kotlin/kotlinc/bin/kotlinc'
 subprocess.run(['bash', compiler, str(path), '-include-runtime', '-d', str(binary)], check=True, env=env, capture_output=True)
 subprocess.run([env['JAVA_HOME'] + '/bin/java', '-jar', str(binary)], check=True)
