package games.linn.translator.engine

import android.content.Context
import java.io.File

/** Layout of the model folder pushed by scripts/push_models.sh (see scripts/fetch_device_models.sh). */
class ModelPaths(context: Context) {
    val root: File = File(context.getExternalFilesDir(null), "models")

    fun mt(direction: Direction) = File(root, "mt/${direction.key}")
    val whisper get() = File(root, "stt/ggml-small-q5_1.bin")
    val vad get() = File(root, "vad/silero_vad.onnx")
    fun ttsDir(lang: Lang) = File(root, "tts/${lang.code}")
    /** Tesseract wants the parent of the `tessdata` folder. */
    val tesseractRoot get() = root

    fun missing(): List<String> = buildList {
        for (d in listOf(Direction.UK_DE, Direction.DE_UK)) {
            if (!File(mt(d), "model.bin").exists()) add("mt/${d.key}")
        }
        if (!whisper.exists()) add("stt/${whisper.name}")
        if (!vad.exists()) add("vad/${vad.name}")
        for (l in Lang.entries) {
            if (ttsDir(l).listFiles { f -> f.extension == "onnx" }.isNullOrEmpty()) add("tts/${l.code}")
            if (!File(root, "tessdata/${l.tesseract}.traineddata").exists()) add("tessdata/${l.tesseract}")
        }
    }
}
