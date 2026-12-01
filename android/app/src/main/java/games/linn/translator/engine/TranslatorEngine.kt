package games.linn.translator.engine

import org.json.JSONObject
import java.io.File

class TranslatorEngine private constructor(private var handle: Long) : AutoCloseable {

    /** Translates [text] sentence by sentence, preserving line breaks. */
    @Synchronized
    fun translate(text: String, beam: Int = 2): String {
        check(handle != 0L) { "engine closed" }
        val pieces = SentenceSplitter.split(text)
        val toTranslate = pieces.filter { it.text.isNotEmpty() }
        if (toTranslate.isEmpty()) return ""
        val raw = nativeTranslate(handle, Array(toTranslate.size) { toTranslate[it].text.encodeToByteArray() }, beam)
        val translated = raw.iterator()
        return buildString {
            for (p in pieces) {
                if (p.text.isNotEmpty()) append(translated.next().decodeToString())
                append(p.separator)
            }
        }
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) nativeDestroy(handle)
        handle = 0
    }

    companion object {
        init { System.loadLibrary("native") }

        fun load(dir: File, threads: Int = 4): TranslatorEngine {
            val manifest = JSONObject(File(dir, "manifest.json").readText())
            val prefix = manifest.optString("source_prefix").takeIf { it.isNotEmpty() && it != "null" }
            return TranslatorEngine(nativeCreate(dir.absolutePath, prefix, threads))
        }

        @JvmStatic private external fun nativeCreate(dir: String, sourcePrefix: String?, threads: Int): Long
        @JvmStatic private external fun nativeTranslate(handle: Long, sentences: Array<ByteArray>, beam: Int): Array<ByteArray>
        @JvmStatic private external fun nativeDestroy(handle: Long)
    }
}
