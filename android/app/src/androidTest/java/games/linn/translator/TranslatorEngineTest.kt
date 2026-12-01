package games.linn.translator

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import games.linn.translator.engine.Direction
import games.linn.translator.engine.Lang
import games.linn.translator.engine.ModelPaths
import games.linn.translator.engine.OcrEngine
import games.linn.translator.engine.TtsEngine
import games.linn.translator.engine.TranslatorEngine
import games.linn.translator.engine.SherpaAsrEngine
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Needs models on the device: scripts/push_models.sh. */
@RunWith(AndroidJUnit4::class)
class TranslatorEngineTest {
    private val paths = ModelPaths(InstrumentationRegistry.getInstrumentation().targetContext)

    private fun check(direction: Direction, cases: List<Pair<String, List<String>>>) {
        assertTrue("models missing, run scripts/push_models.sh: ${paths.missing()}", paths.missing().isEmpty())
        TranslatorEngine.load(paths.mt(direction)).use { engine ->
            engine.translate("Warm-up.")
            val times = mutableListOf<Long>()
            for ((src, expected) in cases) {
                val t = SystemClock.elapsedRealtime()
                val out = engine.translate(src)
                times += SystemClock.elapsedRealtime() - t
                Log.i(TAG, "${direction.key}: '$src' -> '$out' (${times.last()} ms)")
                assertTrue("'$out' should contain one of $expected", expected.any { out.contains(it, ignoreCase = true) })
            }
            val median = times.sorted()[times.size / 2]
            Log.i(TAG, "${direction.key} median ${median} ms")
            assertTrue("median latency $median ms too high", median < MAX_MEDIAN_MS)
        }
    }

    @Test fun ukToDe() = check(Direction.UK_DE, listOf(
        "Де знаходиться вокзал?" to listOf("Bahnhof"),
        "Мені потрібен лікар." to listOf("Arzt", "Ärztin"),
        "Дякую за допомогу!" to listOf("Danke", "Hilfe"),
        "Я шукаю роботу в Берліні." to listOf("Arbeit", "Job"),
    ))

    @Test fun deToUk() = check(Direction.DE_UK, listOf(
        "Wo ist der Bahnhof?" to listOf("вокзал"),
        "Ich brauche einen Arzt." to listOf("лікар"),
        "Vielen Dank für Ihre Hilfe!" to listOf("дяку"),
        "Bitte füllen Sie dieses Formular aus." to listOf("форм", "бланк", "анкет"),
    ))

    @Test fun multiSentenceKeepsLines() {
        assertTrue(paths.missing().isEmpty())
        TranslatorEngine.load(paths.mt(Direction.DE_UK)).use {
            val out = it.translate("Guten Morgen. Wie geht es Ihnen?\nIch heiße Anna.")
            assertTrue(out, out.lines().size == 2)
        }
    }

    @Test fun asrHandlesSilence() {
        assertTrue(paths.missing().isEmpty())
        SherpaAsrEngine.load(paths.asr).use { asr ->
            val t = SystemClock.elapsedRealtime()
            val out = asr.transcribe(FloatArray(16000))
            Log.i(TAG, "asr 1 s silence: '$out' ${SystemClock.elapsedRealtime() - t} ms")
            assertTrue("hallucinated '$out'", out.length < 5)
        }
    }

    @Test fun ocrReadsCyrillicAndGerman() {
        assertTrue(paths.missing().isEmpty())
        OcrEngine(paths).use { ocr ->
            for ((lang, text) in listOf(Lang.UK to "Вихід заборонено", Lang.DE to "Ausgang verboten")) {
                val out = ocr.recognize(render(text), lang)
                Log.i(TAG, "ocr $lang: '$out'")
                assertTrue("'$out' != '$text'", out.contains(text.split(" ")[0], ignoreCase = true))
            }
        }
    }

    @Test fun ttsSpeaksBothLanguages() {
        assertTrue(paths.missing().isEmpty())
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        TtsEngine(ctx, paths).use { tts ->
            tts.load()
            for ((lang, text) in listOf(Lang.UK to "Добрий день!", Lang.DE to "Guten Tag!")) {
                val t = SystemClock.elapsedRealtime()
                tts.speak(text, lang)
                Log.i(TAG, "tts $lang: ${SystemClock.elapsedRealtime() - t} ms incl. playback")
            }
        }
    }

    /** TTS -> STT round trip: proves both voices produce intelligible speech without a microphone. */
    @Test fun ttsAsrRoundTrip() {
        assertTrue(paths.missing().isEmpty())
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        TtsEngine(ctx, paths).use { tts ->
            tts.load()
            SherpaAsrEngine.load(paths.asr).use { stt ->
                for ((lang, text) in listOf(Lang.UK to "Де знаходиться найближча аптека?", Lang.DE to "Wo ist die nächste Apotheke?")) {
                    val (pcm, rate) = tts.synthesize(text, lang)
                    val t = SystemClock.elapsedRealtime()
                    val heard = stt.transcribe(resample(pcm, rate, 16000))
                    Log.i(TAG, "roundtrip $lang: '$text' -> '$heard' (stt ${SystemClock.elapsedRealtime() - t} ms, ${pcm.size * 1000L / rate} ms audio)")
                    val key = if (lang == Lang.UK) "аптек" else "Apotheke"
                    assertTrue("'$heard' should contain '$key'", heard.contains(key, ignoreCase = true))
                }
            }
        }
    }

    private fun resample(x: FloatArray, from: Int, to: Int): FloatArray {
        val n = (x.size.toLong() * to / from).toInt()
        return FloatArray(n) { i ->
            val pos = i.toDouble() * from / to
            val j = pos.toInt().coerceAtMost(x.size - 2)
            val f = (pos - j).toFloat()
            x[j] * (1 - f) + x[j + 1] * f
        }
    }

    private fun render(text: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 64f; color = Color.BLACK }
        val bmp = Bitmap.createBitmap((paint.measureText(text) + 80).toInt(), 140, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(Color.WHITE); drawText(text, 40f, 95f, paint) }
        return bmp
    }

    private companion object {
        const val TAG = "TranslatorTest"
        const val MAX_MEDIAN_MS = 1500L
    }
}
