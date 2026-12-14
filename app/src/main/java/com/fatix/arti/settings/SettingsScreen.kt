package com.fatix.arti.settings

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.AppSettings
import com.fatix.arti.data.Keys
import com.fatix.arti.data.Languages
import com.fatix.arti.speech.SpeechHelper
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as FatiXApp).container
    val settings = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val sttNote: String = SpeechHelper(app).availabilityNote()
    fun setTheme(v: String) = viewModelScope.launch { c.settings.set(Keys.THEME, v) }
    fun setRate(v: Float) = viewModelScope.launch { c.settings.set(Keys.RATE, v) }
    fun setVolume(v: Float) = viewModelScope.launch { c.settings.set(Keys.VOLUME, v) }
    fun setAutoSpeak(v: Boolean) = viewModelScope.launch { c.settings.set(Keys.AUTO_SPEAK, v) }
    fun setVoice(code: String, name: String?) = viewModelScope.launch { c.settings.setVoice(code, name) }
    fun voices(code: String) = c.tts.voicesFor(Languages.find(code)?.speechTag ?: code)
    fun test(code: String) = viewModelScope.launch { c.speaker.speak("Fati-X Arti", code) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onOpenModels: () -> Unit, vm: SettingsViewModel = viewModel()) {
    val s by vm.settings.collectAsState()
    var voiceLang by remember { mutableStateOf("id") }
    var langMenu by remember { mutableStateOf(false) }
    var voiceMenu by remember { mutableStateOf(false) }
    val voices = remember(voiceLang) { vm.voices(voiceLang) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Pengaturan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)

        Card(onClick = onOpenModels, shape = MaterialTheme.shapes.large) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kelola Bahasa Offline", fontWeight = FontWeight.Bold)
                    Text("Unduh atau hapus model terjemahan", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Filled.ChevronRight, null)
            }
        }

        Card(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text("Tema", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Sistem", "light" to "Terang", "dark" to "Gelap").forEach { (k, label) ->
                        FilterChip(selected = s.theme == k, onClick = { vm.setTheme(k) }, label = { Text(label) })
                    }
                }
            }
        }

        Card(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text("Suara", fontWeight = FontWeight.Bold)
                Text("Kecepatan: ${"%.1f".format(Locale.US, s.speechRate)}x", style = MaterialTheme.typography.labelMedium)
                Slider(value = s.speechRate, onValueChange = { vm.setRate((Math.round(it * 10) / 10f)) }, valueRange = 0.5f..2f)
                Text("Volume: ${(s.volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = s.volume, onValueChange = { vm.setVolume(it) }, valueRange = 0f..1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bacakan otomatis di Percakapan", Modifier.weight(1f))
                    Switch(checked = s.autoSpeak, onCheckedChange = vm::setAutoSpeak)
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Pilihan suara per bahasa", fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { langMenu = true }) { Text(Languages.nameOf(voiceLang)) }
                        DropdownMenu(expanded = langMenu, onDismissRequest = { langMenu = false }) {
                            Languages.all.forEach { l -> DropdownMenuItem(text = { Text(l.name) }, onClick = { voiceLang = l.code; langMenu = false }) }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { voiceMenu = true }, enabled = voices.isNotEmpty()) {
                            Text(s.voices[voiceLang] ?: if (voices.isEmpty()) "Tidak ada suara" else "Bawaan", maxLines = 1)
                        }
                        DropdownMenu(expanded = voiceMenu, onDismissRequest = { voiceMenu = false }) {
                            DropdownMenuItem(text = { Text("Bawaan") }, onClick = { vm.setVoice(voiceLang, null); voiceMenu = false })
                            voices.forEach { v -> DropdownMenuItem(text = { Text(v.name) }, onClick = { vm.setVoice(voiceLang, v.name); voiceMenu = false }) }
                        }
                    }
                    IconButton(onClick = { vm.test(voiceLang) }) { Icon(Icons.Filled.PlayArrow, "Uji suara") }
                }
            }
        }

        Card(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text("Pengenalan suara", fontWeight = FontWeight.Bold)
                Text(vm.sttNote, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                Text("Privasi", fontWeight = FontWeight.Bold)
                Text("Terjemahan, deteksi bahasa, dan OCR berjalan di perangkat. Tidak ada akun, tidak ada pengumpulan teks. Internet hanya dipakai saat Anda mengunduh model bahasa. Riwayat disimpan lokal dan bisa dihapus kapan saja.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text("Fati-X Arti v1.0.0 · com.fatix.arti", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
