package games.linn.translator.ui

import android.app.Application
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import games.linn.translator.engine.Direction
import games.linn.translator.BuildConfig
import games.linn.translator.engine.Lang
import games.linn.translator.engine.ModelDownloader
import games.linn.translator.engine.ModelPaths
import games.linn.translator.engine.OcrEngine
import games.linn.translator.engine.TranslatorEngine
import games.linn.translator.engine.TtsEngine
import games.linn.translator.engine.WhisperEngine
import games.linn.translator.input.SpeechRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

sealed interface ModelStatus {
    data object Loading : ModelStatus
    data class Missing(val items: List<String>, val path: String, val canDownload: Boolean) : ModelStatus
    data class Downloading(val done: Long, val total: Long, val file: String) : ModelStatus
    data object Ready : ModelStatus
    data class Failed(val message: String) : ModelStatus
}

data class UiState(
    val status: ModelStatus = ModelStatus.Loading,
    val speechReady: Boolean = false,
    val direction: Direction = Direction.UK_DE,
    val input: String = "",
    val output: String = "",
    val translating: Boolean = false,
    val listening: Lang? = null,
    val transcribing: Boolean = false,
    val speaking: Boolean = false,
    val level: Float = 0f,
    val timing: String = "",
    val error: String? = null,
    val history: List<HistoryEntry> = emptyList(),
)

@OptIn(FlowPreview::class)
class TranslatorViewModel(app: Application) : AndroidViewModel(app) {
    private val paths = ModelPaths(app)
    private val history = History(File(app.filesDir, "history.json"))
    private val _state = MutableStateFlow(UiState(history = history.load()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    // WHY: native engines are not thread-safe across calls; one dedicated thread per pipeline stage.
    private val mtThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val sttThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val ttsThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    private val mt = mutableMapOf<Direction, TranslatorEngine>()
    private var whisper: WhisperEngine? = null
    private var recorder: SpeechRecorder? = null
    private var tts: TtsEngine? = null
    private val ocr = OcrEngine(paths)
    private var translatedKey: Pair<String, Direction>? = null

    init {
        loadModels()
        viewModelScope.launch {
            _state.map { it.input to it.direction }.distinctUntilChanged().drop(1).debounce(350).collect { translateNow() }
        }
    }

    fun loadModels() {
        val missing = paths.missing()
        if (missing.isNotEmpty()) {
            _state.update { it.copy(status = ModelStatus.Missing(missing, paths.root.absolutePath, BuildConfig.MODELS_URL.isNotEmpty())) }
            return
        }
        _state.update { it.copy(status = ModelStatus.Loading) }
        viewModelScope.launch {
            try {
                // Text translation first so the app is usable while speech models load.
                withContext(mtThread) {
                    val t = SystemClock.elapsedRealtime()
                    for (d in listOf(Direction.UK_DE, Direction.DE_UK)) mt.getOrPut(d) { TranslatorEngine.load(paths.mt(d)) }
                    Log.i(TAG, "MT loaded in ${SystemClock.elapsedRealtime() - t} ms")
                }
                _state.update { it.copy(status = ModelStatus.Ready) }
                withContext(sttThread) {
                    whisper = WhisperEngine.load(paths.whisper)
                    recorder = SpeechRecorder(paths.vad)
                }
                withContext(ttsThread) { tts = TtsEngine(getApplication(), paths).also { it.load() } }
                _state.update { it.copy(speechReady = true) }
            } catch (e: Exception) {
                Log.e(TAG, "model load failed", e)
                _state.update { it.copy(status = ModelStatus.Failed(e.message ?: e.toString())) }
            }
        }
    }

    fun downloadModels() {
        if (BuildConfig.MODELS_URL.isEmpty()) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ModelDownloader(BuildConfig.MODELS_URL, paths).download { p ->
                        _state.update { it.copy(status = ModelStatus.Downloading(p.doneBytes, p.totalBytes, p.file)) }
                    }
                }
                loadModels()
            } catch (e: Exception) {
                Log.e(TAG, "download failed", e)
                _state.update { it.copy(status = ModelStatus.Failed("Download: ${e.message}")) }
            }
        }
    }

    fun setInput(text: String) = _state.update { it.copy(input = text) }

    fun swap() = _state.update { it.copy(direction = it.direction.swapped(), input = it.output, output = it.input) }

    fun setDirection(d: Direction) = _state.update { it.copy(direction = d) }

    fun clear() = _state.update { it.copy(input = "", output = "", timing = "") }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun showError(message: String) = _state.update { it.copy(error = message) }

    private suspend fun translateNow(): String {
        val s = _state.value
        val engine = mt[s.direction] ?: return ""
        if (s.input.isBlank()) {
            _state.update { it.copy(output = "") }
            return ""
        }
        val key = s.input to s.direction
        // WHY: speech/OCR translate eagerly and the debounced input collector fires for the same text again.
        if (key == translatedKey) return s.output
        _state.update { it.copy(translating = true) }
        return try {
            val t0 = SystemClock.elapsedRealtime()
            val out = withContext(mtThread) { engine.translate(s.input) }
            val ms = SystemClock.elapsedRealtime() - t0
            _state.update { st ->
                if (st.input != s.input || st.direction != s.direction) st.copy(translating = false)
                else st.copy(output = out, translating = false, timing = "MT ${ms} ms")
            }
            translatedKey = key
            out
        } catch (e: Exception) {
            Log.e(TAG, "translate failed", e)
            _state.update { it.copy(translating = false, error = e.message) }
            ""
        }
    }

    fun commitToHistory() {
        val s = _state.value
        if (s.input.isBlank() || s.output.isBlank()) return
        if (s.history.firstOrNull()?.source == s.input) return
        val updated = listOf(HistoryEntry(s.input, s.output, s.direction.key, System.currentTimeMillis())) + s.history
        _state.update { it.copy(history = updated) }
        viewModelScope.launch(Dispatchers.IO) { history.save(updated) }
    }

    fun restore(entry: HistoryEntry) {
        val d = if (entry.direction == Direction.UK_DE.key) Direction.UK_DE else Direction.DE_UK
        _state.update { it.copy(direction = d, input = entry.source, output = entry.target) }
    }

    /** Record [lang] speech, transcribe, translate; in conversation mode also speak the result. */
    fun listen(lang: Lang, speakResult: Boolean) {
        val rec = recorder ?: return
        val stt = whisper ?: return
        if (_state.value.listening != null) { rec.stop(); return }
        stopSpeaking()
        _state.update { it.copy(listening = lang, direction = Direction(lang, lang.other), error = null) }
        viewModelScope.launch {
            try {
                val pcm = withContext(sttThread) { rec.record { lvl -> _state.update { it.copy(level = lvl) } } }
                _state.update { it.copy(listening = null, level = 0f, transcribing = true) }
                if (pcm.size < SpeechRecorder.SAMPLE_RATE / 4) {
                    _state.update { it.copy(transcribing = false) }
                    return@launch
                }
                val t0 = SystemClock.elapsedRealtime()
                val text = withContext(sttThread) { stt.transcribe(pcm, lang) }
                val sttMs = SystemClock.elapsedRealtime() - t0
                _state.update { it.copy(transcribing = false, input = text) }
                val t1 = SystemClock.elapsedRealtime()
                val out = translateNow()
                val mtMs = SystemClock.elapsedRealtime() - t1
                _state.update { it.copy(timing = "STT ${sttMs} ms · MT ${mtMs} ms · ${pcm.size / 16} ms Audio") }
                Log.i(TAG, "utterance: stt=${sttMs}ms mt=${mtMs}ms audio=${pcm.size / 16}ms")
                commitToHistory()
                if (speakResult) speak(out, lang.other)
            } catch (e: Exception) {
                Log.e(TAG, "listen failed", e)
                _state.update { it.copy(listening = null, transcribing = false, level = 0f, error = e.message) }
            }
        }
    }

    fun speak(text: String = _state.value.output, lang: Lang = _state.value.direction.target) {
        val engine = tts ?: return
        if (text.isBlank()) return
        if (_state.value.speaking) { stopSpeaking(); return }
        _state.update { it.copy(speaking = true) }
        viewModelScope.launch {
            try {
                withContext(ttsThread) { engine.speak(text, lang) }
            } catch (e: Exception) {
                Log.e(TAG, "tts failed", e)
                _state.update { it.copy(error = e.message) }
            } finally {
                _state.update { it.copy(speaking = false) }
            }
        }
    }

    fun stopSpeaking() = tts?.stop()

    fun recognize(bitmap: Bitmap) {
        val lang = _state.value.direction.source
        _state.update { it.copy(transcribing = true, error = null) }
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.Default) { ocr.recognize(bitmap, lang) }
                _state.update { it.copy(input = text, transcribing = false) }
            } catch (e: Exception) {
                Log.e(TAG, "ocr failed", e)
                _state.update { it.copy(transcribing = false, error = e.message) }
            }
        }
    }

    override fun onCleared() {
        recorder?.stop()
        tts?.close()
        recorder?.close()
        whisper?.close()
        mt.values.forEach { it.close() }
        ocr.close()
        listOf(mtThread, sttThread, ttsThread).forEach { it.close() }
    }

    private companion object { const val TAG = "TranslatorVM" }
}
