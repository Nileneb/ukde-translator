package games.linn.translator.engine

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File

/**
 * NeMo transducer (FastConformer / Parakeet-TDT) via sherpa-onnx. Multilingual and non-autoregressive:
 * one encoder pass per utterance instead of whisper's token-by-token decoding.
 */
class SherpaAsrEngine private constructor(private val recognizer: OfflineRecognizer) : AutoCloseable {

    /** [pcm]: mono float samples at 16 kHz. The model detects the language itself. */
    @Synchronized
    fun transcribe(pcm: FloatArray): String {
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(pcm, 16000)
            recognizer.decode(stream)
            return recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }

    override fun close() = recognizer.release()

    companion object {
        fun load(dir: File, threads: Int = 4): SherpaAsrEngine {
            fun f(name: String) = File(dir, name).also { check(it.exists()) { "missing $it" } }.absolutePath
            val config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    transducer = OfflineTransducerModelConfig(
                        encoder = f("encoder.int8.onnx"), decoder = f("decoder.int8.onnx"), joiner = f("joiner.int8.onnx"),
                    ),
                    tokens = f("tokens.txt"),
                    modelType = "nemo_transducer",
                    numThreads = threads,
                ),
            )
            return SherpaAsrEngine(OfflineRecognizer(config = config))
        }
    }
}
