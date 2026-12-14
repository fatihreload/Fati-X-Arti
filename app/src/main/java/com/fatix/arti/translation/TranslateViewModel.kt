package com.fatix.arti.translation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.Keys
import com.fatix.arti.data.Languages
import com.fatix.arti.database.HistoryEntity
import com.fatix.arti.offline.ModelManager
import com.fatix.arti.speech.SpeechHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TranslateUi(
    val input: String = "",
    val output: String = "",
    val source: String = Languages.AUTO,
    val target: String = "en",
    val detected: String? = null,
    val usedSource: String? = null,
    val pivot: Boolean = false,
    val loading: Boolean = false,
    val message: String? = null,
    val missing: List<String> = emptyList(),
    val historyId: Long? = null,
    val favorite: Boolean = false,
    val listening: Boolean = false,
    val partial: String = "",
)

class TranslateViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as FatiXApp).container
    private val stt = SpeechHelper(app)
    private val _ui = MutableStateFlow(TranslateUi())
    val ui: StateFlow<TranslateUi> = _ui.asStateFlow()
    val models = c.models.states
    val sttNote: String get() = stt.availabilityNote()

    init {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            _ui.update { it.copy(source = s.source, target = s.target) }
        }
        c.models.refresh()
    }

    fun setInput(t: String) = _ui.update { it.copy(input = t, message = null, missing = emptyList()) }
    fun setMessage(m: String?) = _ui.update { it.copy(message = m) }
    fun clear() = _ui.update { it.copy(input = "", output = "", detected = null, message = null, missing = emptyList(), historyId = null, favorite = false) }

    fun setSource(code: String) {
        _ui.update { it.copy(source = code, detected = null, message = null, missing = emptyList()) }
        viewModelScope.launch { c.settings.set(Keys.SOURCE, code) }
    }

    fun setTarget(code: String) {
        _ui.update { it.copy(target = code, message = null, missing = emptyList()) }
        viewModelScope.launch { c.settings.set(Keys.TARGET, code) }
    }

    fun swap() {
        val st = _ui.value
        val newTarget = if (st.source == Languages.AUTO) (st.detected ?: return) else st.source
        val newSource = st.target
        _ui.update { it.copy(source = newSource, target = newTarget, input = it.output.ifBlank { it.input }, output = "", detected = null, historyId = null, favorite = false, message = null, missing = emptyList()) }
        viewModelScope.launch { c.settings.set(Keys.SOURCE, newSource); c.settings.set(Keys.TARGET, newTarget) }
    }

    fun translate() {
        val st = _ui.value
        val text = st.input.trim()
        if (text.isEmpty() || st.loading) return
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, message = null, missing = emptyList(), output = "") }
            var src = st.source
            var detected: String? = null
            if (src == Languages.AUTO) {
                detected = try { c.detector.detect(text) } catch (e: Exception) { null }
                if (detected == null) {
                    _ui.update { it.copy(loading = false, message = "Bahasa teks tidak dapat dideteksi atau belum didukung. Pilih bahasa sumber secara manual.") }
                    return@launch
                }
                src = detected
            }
            c.models.refreshNow()
            val missing = ModelManager.required(src, st.target).filter { !c.models.isReady(it) }
            if (missing.isNotEmpty()) {
                _ui.update {
                    it.copy(loading = false, detected = detected, missing = missing,
                        message = "Model bahasa belum siap offline: ${missing.joinToString { n -> Languages.nameOf(n) }}. Unduh dulu di Kelola Bahasa Offline.")
                }
                return@launch
            }
            try {
                val out = c.engine.translate(text, src, st.target)
                val id = c.history.insert(HistoryEntity(sourceText = text, translatedText = out, sourceLang = src, targetLang = st.target, createdAt = System.currentTimeMillis()))
                _ui.update { it.copy(loading = false, output = out, detected = detected, usedSource = src, pivot = ModelManager.isPivot(src, st.target), historyId = id, favorite = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(loading = false, message = "Terjemahan gagal: ${e.message ?: "kesalahan tidak diketahui"}") }
            }
        }
    }

    fun toggleFavorite() {
        val id = _ui.value.historyId ?: return
        val fav = !_ui.value.favorite
        _ui.update { it.copy(favorite = fav) }
        viewModelScope.launch { c.history.setFavorite(id, fav) }
    }

    fun speakOutput() {
        val st = _ui.value
        if (st.output.isBlank()) return
        viewModelScope.launch { c.speaker.speak(st.output, st.target)?.let { m -> setMessage(m) } }
    }

    fun startListening() {
        val st = _ui.value
        val lang = if (st.source == Languages.AUTO) {
            setMessage("Pilih bahasa sumber (bukan Deteksi otomatis) untuk input suara."); return
        } else Languages.find(st.source) ?: return
        _ui.update { it.copy(listening = true, partial = "", message = null) }
        stt.start(
            tag = lang.speechTag,
            onListening = {},
            onPartial = { p -> _ui.update { it.copy(partial = p) } },
            onFinal = { text ->
                _ui.update { it.copy(listening = false, partial = "", input = text) }
                translate()
            },
            onFailure = { m -> _ui.update { it.copy(listening = false, partial = "", message = m) } },
        )
    }

    fun stopListening() { stt.stop(); _ui.update { it.copy(listening = false, partial = "") } }

    override fun onCleared() { stt.stop(); super.onCleared() }
}
