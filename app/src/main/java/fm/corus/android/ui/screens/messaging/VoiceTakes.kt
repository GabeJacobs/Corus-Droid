package fm.corus.android.ui.screens.messaging

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Each pause finalizes an independently playable AAC take. Remux the original
 * samples without re-encoding, skipping the gaps spent reviewing the note. */
internal fun joinVoiceTakes(takes: List<File>, output: File): File {
    require(takes.isNotEmpty())
    if (takes.size == 1) return takes.first()
    val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    try {
        val buffer = ByteBuffer.allocateDirect(64 * 1024)
        val sample = MediaCodec.BufferInfo()
        var track = -1
        var nextUs = 0L
        for (take in takes) {
            val reader = MediaExtractor()
            try {
                reader.setDataSource(take.path)
                val format = reader.getTrackFormat(0)
                check(format.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC)
                check(format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 1)
                check(format.getInteger(MediaFormat.KEY_SAMPLE_RATE) == 24_000)
                if (track == -1) {
                    track = muxer.addTrack(format)
                    muxer.start()
                }
                reader.selectTrack(0)
                val firstUs = reader.sampleTime
                val offset = nextUs - firstUs
                do {
                    buffer.clear()
                    val size = reader.readSampleData(buffer, 0)
                    check(size > 0)
                    val timeUs = reader.sampleTime + offset
                    sample.set(0, size, timeUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                    muxer.writeSampleData(track, buffer, sample)
                    // AAC-LC samples contain 1024 frames at the recorder's 24 kHz.
                    nextUs = timeUs + 1_024_000_000L / 24_000
                } while (reader.advance())
            } finally {
                reader.release()
            }
        }
        muxer.stop()
        return output
    } finally {
        muxer.release()
    }
}
