package com.fatix.arti.history

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.Languages
import com.fatix.arti.database.HistoryEntity
import com.fatix.arti.ui.components.copyToClipboard
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as FatiXApp).container
    val all = c.history.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites = c.history.observeFavorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun toggle(e: HistoryEntity) { viewModelScope.launch { c.history.setFavorite(e.id, !e.favorite) } }
    fun delete(e: HistoryEntity) { viewModelScope.launch { c.history.delete(e.id) } }
    fun clearAll() { viewModelScope.launch { c.history.clearNonFavorites() } }
    fun speak(e: HistoryEntity) { viewModelScope.launch { c.speaker.speak(e.translatedText, e.targetLang) } }
}

@Composable
fun HistoryScreen(vm: HistoryViewModel = viewModel()) {
    val all by vm.all.collectAsState()
    val fav by vm.favorites.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val list = if (tab == 0) all else fav
    val ctx = LocalContext.current
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Riwayat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { confirm = true }, enabled = all.any { !it.favorite }) { Icon(Icons.Filled.DeleteSweep, "Hapus riwayat") }
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Semua") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Favorit") })
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (tab == 0) "Belum ada riwayat terjemahan." else "Belum ada favorit.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            items(list, key = { it.id }) { e ->
                Card(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${Languages.nameOf(e.sourceLang)} → ${Languages.nameOf(e.targetLang)} · ${fmt.format(Date(e.createdAt))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(e.sourceText, maxLines = 3, style = MaterialTheme.typography.bodyMedium)
                        Text(e.translatedText, maxLines = 4, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Row {
                            IconButton(onClick = { vm.speak(e) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, "Bacakan") }
                            IconButton(onClick = { copyToClipboard(ctx, e.translatedText) }) { Icon(Icons.Filled.ContentCopy, "Salin") }
                            IconButton(onClick = { vm.toggle(e) }) { Icon(if (e.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Favorit", tint = if (e.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface) }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { vm.delete(e) }) { Icon(Icons.Filled.Delete, "Hapus") }
                        }
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false }, title = { Text("Hapus riwayat?") },
        text = { Text("Semua riwayat yang bukan favorit akan dihapus. Favorit tetap disimpan.") },
        confirmButton = { TextButton(onClick = { vm.clearAll(); confirm = false }) { Text("Hapus") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } },
    )
}
