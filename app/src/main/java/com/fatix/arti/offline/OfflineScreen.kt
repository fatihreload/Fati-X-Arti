package com.fatix.arti.offline

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.Languages
import com.fatix.arti.ui.components.statusColor
import com.fatix.arti.ui.components.statusLabel

class OfflineViewModel(app: Application) : AndroidViewModel(app) {
    private val m = (app as FatiXApp).container.models
    val states = m.states
    fun refresh() = m.refresh()
    fun download(code: String, wifiOnly: Boolean) = m.download(code, wifiOnly)
    fun delete(code: String) = m.delete(code)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineScreen(onBack: () -> Unit, vm: OfflineViewModel = viewModel()) {
    val states by vm.states.collectAsState()
    var query by remember { mutableStateOf("") }
    var wifiOnly by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }
    val list = remember(query) { Languages.all.filter { it.name.contains(query, true) || it.code.equals(query, true) } }
    val readyCount = states.values.count { it.status == ModelStatus.READY }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bahasa Offline", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            Text("$readyCount dari ${Languages.all.size} bahasa siap offline", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("Unduh model sekali (butuh internet), setelah itu terjemahan berjalan tanpa internet. Pasangan non-Inggris ↔ non-Inggris memakai bahasa Inggris sebagai perantara, jadi unduh juga model Inggris.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Unduh hanya lewat Wi-Fi", Modifier.weight(1f))
                Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
            }
            OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, placeholder = { Text("Cari bahasa") }, modifier = Modifier.fillMaxWidth())
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                items(list, key = { it.code }) { l ->
                    val st = states[l.code]
                    Card(shape = MaterialTheme.shapes.medium) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.name, fontWeight = FontWeight.SemiBold)
                                Text("±${l.approxMb} MB · ${statusLabel(st)}", style = MaterialTheme.typography.labelMedium, color = statusColor(st))
                                val err = st?.error
                                if (st?.status == ModelStatus.ERROR && err != null) Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                if (st?.status == ModelStatus.DOWNLOADING) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                            }
                            when (st?.status) {
                                ModelStatus.READY -> IconButton(onClick = { confirmDelete = l.code }) { Icon(Icons.Filled.Delete, "Hapus model") }
                                ModelStatus.DOWNLOADING -> {}
                                ModelStatus.ERROR -> IconButton(onClick = { vm.download(l.code, wifiOnly) }) { Icon(Icons.Filled.Refresh, "Coba lagi") }
                                else -> IconButton(onClick = { vm.download(l.code, wifiOnly) }) { Icon(Icons.Filled.CloudDownload, "Unduh model") }
                            }
                        }
                    }
                }
            }
        }
    }
    confirmDelete?.let { code ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null }, title = { Text("Hapus model ${Languages.nameOf(code)}?") },
            text = { Text("Terjemahan dari/ke bahasa ini tidak bisa dipakai offline sampai diunduh lagi.") },
            confirmButton = { TextButton(onClick = { vm.delete(code); confirmDelete = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Batal") } },
        )
    }
}
