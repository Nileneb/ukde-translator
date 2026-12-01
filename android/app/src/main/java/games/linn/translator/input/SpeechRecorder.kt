package games.linn.translator.input

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Records 16 kHz mono audio until the speaker pauses (Silero VAD) or [stop] is called.
 * Returns only the voiced audio so the recognizer never sees long silence.
 */
class SpeechRecorder(vadModel: File) : AutoCloseable {
    private val vad = Vad(
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = vadModel.absolutePath,
                threshold = 0.5f,
                minSilenceDuration = END_SILENCE_S,
                minSpeechDuration = 0.2f,
                maxSpeechDuration = MAX_UTTERANCE_S,
            ),
            sampleRate = SAMPLE_RATE,
        ),
    )
    private val running = AtomicBoolean(false)

    /** Blocks while recording. [onLevel] gets a 0..1 loudness value for UI feedback. */
    @SuppressLint("MissingPermission") // caller checks RECORD_AUDIO
    fun record(onLevel: (Float) -> Unit = {}): FloatArray {
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, maxOf(minBuf, WINDOW * 8 * 4),
        )
        check(rec.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord init failed" }

        vad.reset()
        val voiced = ArrayList<FloatArray>()
        val buf = FloatArray(WINDOW)
        var heardSpeech = false
        var silentWindows = 0
        running.set(true)
        rec.startRecording()
        try {
            while (running.get()) {
                val n = rec.read(buf, 0, buf.size, AudioRecord.READ_BLOCKING)
                if (n <= 0) error("AudioRecord.read returned $n")
                val chunk = buf.copyOf(n)
                onLevel(rms(chunk))
                vad.acceptWaveform(chunk)
                while (!vad.empty()) { voiced += vad.front().samples; vad.pop() }

                if (vad.isSpeechDetected()) { heardSpeech = true; silentWindows = 0 } else silentWindows++
                val silenceS = silentWindows * WINDOW / SAMPLE_RATE.toFloat()
                if (heardSpeech && voiced.isNotEmpty() && silenceS >= END_SILENCE_S) break
                if (!heardSpeech && silenceS >= NO_SPEECH_TIMEOUT_S) break
            }
        } finally {
            running.set(false)
            rec.stop()
            rec.release()
        }
        vad.flush()
        while (!vad.empty()) { voiced += vad.front().samples; vad.pop() }
        return concat(voiced)
    }

    fun stop() = running.set(false)

    override fun close() = vad.release()

    private fun rms(x: FloatArray): Float {
        var s = 0f
        for (v in x) s += v * v
        return minOf(1f, kotlin.math.sqrt(s / x.size) * 8f)
    }

    private fun concat(parts: List<FloatArray>): FloatArray {
        val out = FloatArray(parts.sumOf { it.size })
        var o = 0
        for (p in parts) { p.copyInto(out, o); o += p.size }
        return out
    }

    companion object {
        const val SAMPLE_RATE = 16000
        private const val WINDOW = 512
        private const val END_SILENCE_S = 0.8f
        private const val NO_SPEECH_TIMEOUT_S = 8f
        private const val MAX_UTTERANCE_S = 25f
    }
}
