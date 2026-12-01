package games.linn.translator.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.util.Log
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/** Piper voices via sherpa-onnx, streamed to an AudioTrack; system TTS if a voice fails to load. */
class TtsEngine(private val context: Context, private val paths: ModelPaths) : AutoCloseable {
    private class Voice(val tts: OfflineTts, val textPhonemes: Boolean)

    private val voices = mutableMapOf<Lang, Voice>()
    private var systemTts: TextToSpeech? = null
    private val stopped = AtomicBoolean(false)
    private var track: AudioTrack? = null

    fun load() {
        piperPhonemizeInitialize(context)
        for (lang in Lang.entries) {
            val dir = paths.ttsDir(lang)
            val onnx = dir.listFiles { f -> f.extension == "onnx" }?.firstOrNull()
            if (onnx == null) {
                Log.w(TAG, "no piper voice in $dir, using system TTS for $lang")
                continue
            }
            val cfg = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(model = onnx.absolutePath, tokens = File(dir, "tokens.txt").absolutePath),
                    numThreads = 2,
                ),
            )
            val meta = JSONObject(File(dir, onnx.name + ".json").readText())
            voices[lang] = Voice(OfflineTts(config = cfg), meta.optString("phoneme_type") == "text")
        }
        if (voices.size < Lang.entries.size) {
            systemTts = TextToSpeech(context) { status -> Log.i(TAG, "system TTS init: $status") }
        }
    }

    /** Blocks until playback finished or [stop] was called. */
    fun speak(text: String, lang: Lang) {
        if (text.isBlank()) return
        stopped.set(false)
        val voice = voices[lang] ?: return speakSystem(text, lang)
        val tts = voice.tts
        val codepoints = if (voice.textPhonemes) textPhonemes(text) else espeakPhonemes(tts, text, lang)

        val rate = tts.sampleRate()
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        t.play()
        var frames = 0
        try {
            // WHY: sherpa-onnx JNI looks up invoke([F)Ljava/lang/Integer; — an invokedynamic lambda
            // only has the erased invoke(Object), so the native call aborts. A real class has both.
            val sink = object : (FloatArray) -> Int {
                override fun invoke(samples: FloatArray): Int {
                    if (stopped.get()) return 0
                    frames += t.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    return 1
                }
            }
            tts.generateWithConfigAndCallback("", GenerationConfig(phonemeCodepoints = codepoints), sink)
            // WHY: write() returns once samples are queued; wait until the head reaches them before releasing.
            while (!stopped.get() && t.playbackHeadPosition < frames) Thread.sleep(20)
        } finally {
            t.release()
            track = null
        }
    }

    private fun espeakPhonemes(tts: OfflineTts, text: String, lang: Lang): Array<IntArray> {
        val phonemes = piperPhonemizeText(text, tts.lang().ifEmpty { lang.code })
            ?: error("piper-phonemize failed for $lang")
        return try { Array(phonemes.numSentences) { phonemes.getPhonemes(it) } } finally { phonemes.close() }
    }

    /** Piper "text" voices (e.g. uk_UA ukrainian_tts) are trained on lowercase NFD characters, one array per sentence. */
    private fun textPhonemes(text: String): Array<IntArray> =
        SentenceSplitter.split(UkrainianNumbers.verbalize(text)).map { it.text }.filter { it.isNotBlank() }
            .map { Normalizer.normalize(it.lowercase(), Normalizer.Form.NFD).codePoints().toArray() }
            .toTypedArray()

    /** Whole utterance at once (no playback); returns samples and their sample rate. */
    fun synthesize(text: String, lang: Lang): Pair<FloatArray, Int> {
        val voice = voices[lang] ?: error("no piper voice for $lang")
        val codepoints = if (voice.textPhonemes) textPhonemes(text) else espeakPhonemes(voice.tts, text, lang)
        val audio = voice.tts.generateWithConfig("", GenerationConfig(phonemeCodepoints = codepoints))
        return audio.samples to audio.sampleRate
    }

    fun stop() {
        stopped.set(true)
        track?.pause()
        systemTts?.stop()
    }

    private fun speakSystem(text: String, lang: Lang) {
        val tts = systemTts ?: error("no TTS available for $lang")
        tts.language = Locale.forLanguageTag(lang.code)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "utt")
    }

    override fun close() {
        stop()
        voices.values.forEach { it.tts.release() }
        voices.clear()
        systemTts?.shutdown()
    }

    private companion object { const val TAG = "TtsEngine" }
}
