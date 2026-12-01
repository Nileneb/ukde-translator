package games.linn.translator

import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import games.linn.translator.engine.Lang
import games.linn.translator.engine.SherpaAsrEngine
import games.linn.translator.engine.TranslatorEngine
import games.linn.translator.engine.WhisperEngine
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * On-device speed comparison. Needs scripts/push_bench.sh; run with
 * `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=games.linn.translator.DeviceBenchmark`.
 * Results: `adb logcat -s Bench`.
 */
@RunWith(AndroidJUnit4::class)
class DeviceBenchmark {
    private val root = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "bench")

    @Test fun translation() {
        assertTrue("run scripts/push_bench.sh", File(root, "mt").isDirectory)
        for (dir in File(root, "mt").listFiles()!!.sortedBy { it.name }) {
            val src = File(root, dir.name.substringBefore("-") + ".txt").readLines()
            for (threads in listOf(2, 4)) {
                TranslatorEngine.load(dir, threads).use { e ->
                    e.translate(src[0])
                    val times = src.map { s -> SystemClock.elapsedRealtime().let { t -> e.translate(s); SystemClock.elapsedRealtime() - t } }.sorted()
                    val words = src.sumOf { it.split(" ").size } / src.size
                    log("mt ${dir.name} threads=$threads p50=${times[times.size / 2]}ms p95=${times[times.size * 95 / 100]}ms (avg $words words/sentence)")
                }
            }
        }
    }

    @Test fun speech() {
        val refs = JSONObject(File(root, "audio/refs.json").readText())
        val models = listOf(File(root, "stt/ggml-base-q5_1.bin"), File(root, "../models/stt/ggml-small-q5_1.bin"))
        for (model in models) {
            assertTrue("missing $model", model.exists())
            val loadT = SystemClock.elapsedRealtime()
            WhisperEngine.load(model).use { w ->
                log("stt ${model.name} load=${SystemClock.elapsedRealtime() - loadT}ms")
                for (threads in listOf(4, 6)) {
                    for (lang in Lang.entries) {
                        var audioMs = 0L; var procMs = 0L; var errs = 0; var words = 0
                        for (name in refs.keys().asSequence().filter { it.startsWith(lang.code) }.sorted()) {
                            val pcm = readWav(File(root, "audio/$name"))
                            val t = SystemClock.elapsedRealtime()
                            val hyp = w.transcribe(pcm, lang, threads)
                            procMs += SystemClock.elapsedRealtime() - t
                            audioMs += pcm.size / 16
                            val (e, n) = wer(refs.getString(name), hyp)
                            errs += e; words += n
                        }
                        log("stt ${model.name} $lang threads=$threads RTF=${"%.2f".format(procMs.toFloat() / audioMs)} WER=${"%.1f".format(100f * errs / words)}% (${audioMs / 1000}s audio)")
                    }
                }
            }
        }
    }

    @Test fun speechOnnx() {
        val refs = JSONObject(File(root, "audio/refs.json").readText())
        for (dir in File(root, "asr").listFiles()!!.sortedBy { it.name }) {
            for (threads in listOf(4, 6)) {
                val loadT = SystemClock.elapsedRealtime()
                SherpaAsrEngine.load(dir, threads).use { asr ->
                    log("asr ${dir.name} threads=$threads load=${SystemClock.elapsedRealtime() - loadT}ms")
                    for (lang in Lang.entries) {
                        var audioMs = 0L; var procMs = 0L; var errs = 0; var words = 0; var shortMs = 0L
                        for (name in refs.keys().asSequence().filter { it.startsWith(lang.code) }.sorted()) {
                            val pcm = readWav(File(root, "audio/$name"))
                            val t = SystemClock.elapsedRealtime()
                            val hyp = asr.transcribe(pcm)
                            procMs += SystemClock.elapsedRealtime() - t
                            audioMs += pcm.size / 16
                            val (e, n) = wer(refs.getString(name), hyp)
                            errs += e; words += n
                        }
                        // Typical care-ward utterance: ~3 s.
                        val clip = readWav(File(root, "audio/${lang.code}_0.wav")).copyOf(3 * 16000)
                        repeat(3) { val t = SystemClock.elapsedRealtime(); asr.transcribe(clip); shortMs = SystemClock.elapsedRealtime() - t }
                        log("asr ${dir.name} $lang threads=$threads RTF=${"%.3f".format(procMs.toFloat() / audioMs)} WER=${"%.1f".format(100f * errs / words)}% 3s-clip=${shortMs}ms")
                    }
                }
            }
        }
    }

    private fun log(msg: String) = Log.i("Bench", msg)

    private fun readWav(f: File): FloatArray {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        b.position(44)
        val s = b.asShortBuffer()
        return FloatArray(s.remaining()) { s.get(it) / 32768f }
    }

    private fun norm(t: String) = t.lowercase().replace(Regex("[^\\p{L}\\p{N}\\s']"), " ").split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun wer(ref: String, hyp: String): Pair<Int, Int> {
        val r = norm(ref); val h = norm(hyp)
        var prev = IntArray(h.size + 1) { it }
        for (i in 1..r.size) {
            val cur = IntArray(h.size + 1); cur[0] = i
            for (j in 1..h.size) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (r[i - 1] == h[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[h.size] to r.size
    }
}
