package games.linn.translator.engine

import java.io.File

class WhisperEngine private constructor(private var handle: Long) : AutoCloseable {

    /** [pcm]: mono float samples at 16 kHz. */
    @Synchronized
    fun transcribe(pcm: FloatArray, lang: Lang, threads: Int = 4): String {
        check(handle != 0L) { "engine closed" }
        return nativeTranscribe(handle, pcm, lang.code, threads).decodeToString().trim()
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) nativeFree(handle)
        handle = 0
    }

    companion object {
        init { System.loadLibrary("native") }

        fun load(model: File) = WhisperEngine(nativeInit(model.absolutePath))

        @JvmStatic private external fun nativeInit(path: String): Long
        @JvmStatic private external fun nativeTranscribe(handle: Long, pcm: FloatArray, lang: String, threads: Int): ByteArray
        @JvmStatic private external fun nativeFree(handle: Long)
    }
}
