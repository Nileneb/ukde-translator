package games.linn.translator.engine

import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI

class OcrEngine(private val paths: ModelPaths) : AutoCloseable {
    private val apis = mutableMapOf<Lang, TessBaseAPI>()

    @Synchronized
    fun recognize(bitmap: Bitmap, lang: Lang): String {
        val api = apis.getOrPut(lang) {
            TessBaseAPI().also {
                check(it.init(paths.tesseractRoot.absolutePath, lang.tesseract, TessBaseAPI.OEM_LSTM_ONLY)) {
                    "tesseract init failed for ${lang.tesseract} in ${paths.tesseractRoot}"
                }
                it.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            }
        }
        api.setImage(bitmap)
        return try { api.utF8Text.orEmpty().trim() } finally { api.clear() }
    }

    @Synchronized
    override fun close() {
        apis.values.forEach { it.recycle() }
        apis.clear()
    }
}
