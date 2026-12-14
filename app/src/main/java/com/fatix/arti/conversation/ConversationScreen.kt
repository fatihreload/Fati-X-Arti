package com.fatix.arti.conversation

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.Keys
import com.fatix.arti.data.Languages
import com.fatix.arti.database.HistoryEntity
import com.fatix.arti.offline.ModelManager
import com.fatix.arti.speech.SpeechHelper
import com.fatix.arti.ui.components.PulsingDot
import com.fatix.arti.ui.components.LanguagePickerDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ChatMsg(val id: Long, val speaker: Int, val original: String, val translated: String, val fromCode: String, val toCode: String)

data class ConvUi(
    val langA: String = "id",
    val langB: String = "en",
    val messages: List<ChatMsg> = emptyList(),
    val listening: Int = -1,   // -1 = tidak ada, 0 = orang 1, 1 = orang 2
    val partial: String = "",
    val busy: Boolean = false,
    val message: String? = null,
)

class ConversationViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as FatiXApp).container
    private val stt = SpeechHelper(app)
    private val _ui = MutableStateFlow(ConvUi())
    val ui = _ui.asStateFlow()
    val models = c.models.states
    private var nextId = 1L

    init {
        viewModelScope.launch {
            val s = c.settings.settings.first()
            _ui.update { it.copy(langA = s.convA, langB = s.convB) }
        }
        c.models.refresh()
    }

    fun setLang(person: Int, code: String) {
        _ui.update { if (person == 0) it.copy(langA = code) else it.copy(langB = code) }
        viewModelScope.launch { c.settings.set(if (person == 0) Keys.CONV_A else Keys.CONV_B, code) }
    }

    fun swapLangs() {
        val st = _ui.value
        setLang(0, st.langB); setLang(1, st.langA)
    }

    fun clear() { _ui.update { it.copy(messages = emptyList(), message = null) }; c.speaker.stop() }

    fun replay(m: ChatMsg) { viewModelScope.launch { c.speaker.speak(m.translated, m.toCode)?.let { e -> _ui.update { it.copy(message = e) } } } }

    fun listen(person: Int) {
        val st = _ui.value
        if (st.listening == person) { stopListening(); return }
        val from = if (person == 0) st.langA else st.langB
        val lang = Languages.find(from) ?: return
        _ui.update { it.copy(listening = person, partial = "", message = null) }
        stt.start(
            tag = lang.speechTag,
            onListening = {},
            onPartial = { p -> _ui.update { it.copy(partial = p) } },
            onFinal = { text -> _ui.update { it.copy(listening = -1, partial = "") }; handle(person, text) },
            onFailure = { m -> _ui.update { it.copy(listening = -1, partial = "", message = m) } },
        )
    }

    fun stopListening() { stt.stop(); _ui.update { it.copy(listening = -1, partial = "") } }
    fun setMessage(m: String?) = _ui.update { it.copy(message = m) }

    private fun handle(person: Int, text: String) {
        val st = _ui.value
        val from = if (person == 0) st.langA else st.langB
        val to = if (person == 0) st.langB else st.langA
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            c.models.refreshNow()
            val missing = ModelManager.required(from, to).filter { !c.models.isReady(it) }
            if (missing.isNotEmpty()) {
                _ui.update { it.copy(busy = false, message = "Model belum siap offline: ${missing.joinToString { n -> Languages.nameOf(n) }}. Unduh di Pengaturan > Kelola Bahasa Offline.") }
                return@launch
            }
            try {
                val out = c.engine.translate(text, from, to)
                val msg = ChatMsg(nextId++, person, text, out, from, to)
                _ui.update { it.copy(busy = false, messages = it.messages + msg) }
                c.history.insert(HistoryEntity(sourceText = text, translatedText = out, sourceLang = from, targetLang = to, createdAt = System.currentTimeMillis()))
                if (c.settings.settings.first().autoSpeak) c.speaker.speak(out, to)?.let { e -> _ui.update { it.copy(message = e) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, message = "Terjemahan gagal: ${e.message}") }
            }
        }
    }

    override fun onCleared() { stt.stop(); super.onCleared() }
}

@Composable
fun ConversationScreen(vm: ConversationViewModel = viewModel()) {
    val ui by vm.ui.collectAsState()
    val models by vm.models.collectAsState()
    val ctx = LocalContext.current
    var pickFor by remember { mutableStateOf<Int?>(null) }
    var pendingPerson by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(ui.messages.size) { if (ui.messages.isNotEmpty()) listState.animateScrollToItem(ui.messages.lastIndex) }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.listen(pendingPerson) else vm.setMessage("Izin mikrofon diperlukan.")
    }
    fun mic(person: Int) {
        pendingPerson = person
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.listen(person)
        else perm.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Percakapan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { confirmClear = true }, enabled = ui.messages.isNotEmpty()) { Icon(Icons.Filled.DeleteSweep, "Hapus percakapan") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { pickFor = 0 }, modifier = Modifier.weight(1f)) { Text("1: ${Languages.nameOf(ui.langA)}", maxLines = 1) }
            IconButton(onClick = vm::swapLangs) { Icon(Icons.Filled.SwapHoriz, "Tukar bahasa", tint = MaterialTheme.colorScheme.primary) }
            FilledTonalButton(onClick = { pickFor = 1 }, modifier = Modifier.weight(1f)) { Text("2: ${Languages.nameOf(ui.langB)}", maxLines = 1) }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.messages.isEmpty()) item {
                Text("Tekan mikrofon Orang 1 atau Orang 2 lalu bicara. Terjemahan muncul seperti chat dan dibacakan otomatis.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            }
            items(ui.messages, key = { it.id }) { m ->
                val mine = m.speaker == 0
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(
                        Modifier.widthIn(max = 300.dp)
                            .background(if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp))
                            .padding(12.dp)
                    ) {
                        Text(m.original, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(m.translated, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { vm.replay(m) }, modifier = Modifier.align(Alignment.End).size(32.dp)) { Icon(Icons.AutoMirrored.Filled.VolumeUp, "Ulangi suara", Modifier.size(20.dp)) }
                    }
                }
            }
        }

        ui.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 4.dp)) }
        if (ui.listening >= 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            PulsingDot(true); Spacer(Modifier.width(8.dp)); Text(if (ui.partial.isBlank()) "Mendengarkan…" else ui.partial)
        }
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (p in 0..1) {
                val active = ui.listening == p
                Button(
                    onClick = { mic(p) }, modifier = Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (p == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, contentColor = if (p == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary),
                ) {
                    Icon(if (active) Icons.Filled.MicOff else Icons.Filled.Mic, null); Spacer(Modifier.width(6.dp))
                    Text("Orang ${p + 1}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    pickFor?.let { p ->
        LanguagePickerDialog(if (p == 0) ui.langA else ui.langB, false, models, { pickFor = null }) { vm.setLang(p, it); pickFor = null }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, title = { Text("Hapus percakapan?") },
        text = { Text("Pesan di layar ini akan dihapus (riwayat tetap tersimpan di tab Riwayat).") },
        confirmButton = { TextButton(onClick = { vm.clear(); confirmClear = false }) { Text("Hapus") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Batal") } },
    )
}
