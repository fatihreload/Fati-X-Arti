package com.fatix.arti.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fatix.arti.data.Languages
import com.fatix.arti.offline.ModelState
import com.fatix.arti.offline.ModelStatus

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Fati-X Arti", text))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    context.startActivity(Intent.createChooser(send, "Bagikan terjemahan"))
}

fun statusLabel(s: ModelState?): String = when (s?.status) {
    ModelStatus.READY -> "Siap Offline"
    ModelStatus.DOWNLOADING -> "Mengunduh"
    ModelStatus.ERROR -> "Error"
    else -> "Belum Diunduh"
}

@Composable
fun statusColor(s: ModelState?): Color = when (s?.status) {
    ModelStatus.READY -> MaterialTheme.colorScheme.primary
    ModelStatus.ERROR -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun PulsingDot(active: Boolean) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "a")
    Box(
        Modifier.size(12.dp).alpha(if (active) a else 1f)
            .background(if (active) Color(0xFFE53935) else Color.Gray, CircleShape)
    )
}

@Composable
fun LanguagePickerDialog(
    current: String,
    includeAuto: Boolean,
    models: Map<String, ModelState>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val list = remember(query) {
        Languages.all.filter { it.name.contains(query, true) || it.code.equals(query, true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih bahasa") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Cari bahasa") }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    if (includeAuto && query.isBlank()) {
                        item { LangRow("Deteksi otomatis", null, current == Languages.AUTO, showStatus = false) { onPick(Languages.AUTO) } }
                    }
                    items(list, key = { it.code }) { l ->
                        LangRow(l.name, models[l.code], current == l.code) { onPick(l.code) }
                    }
                }
            }
        },
    )
}

@Composable
private fun LangRow(name: String, state: ModelState?, selected: Boolean, showStatus: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (showStatus) Text(statusLabel(state), style = MaterialTheme.typography.labelSmall, color = statusColor(state))
        }
        if (selected) Icon(Icons.Filled.Check, contentDescription = "Dipilih", tint = MaterialTheme.colorScheme.primary)
    }
}

/** Pemilih bahasa sumber/tujuan + tombol tukar. */
@Composable
fun LangBar(
    source: String,
    target: String,
    includeAuto: Boolean,
    models: Map<String, ModelState>,
    detected: String?,
    onSource: (String) -> Unit,
    onTarget: (String) -> Unit,
    onSwap: () -> Unit,
) {
    var pick by remember { mutableStateOf<Int?>(null) } // 0 sumber, 1 tujuan
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val srcLabel = if (source == Languages.AUTO && detected != null) "Otomatis (${Languages.nameOf(detected)})" else Languages.nameOf(source)
        FilledTonalButton(onClick = { pick = 0 }, modifier = Modifier.weight(1f)) {
            Text(srcLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onSwap) { Icon(Icons.Filled.SwapHoriz, contentDescription = "Tukar bahasa", tint = MaterialTheme.colorScheme.primary) }
        FilledTonalButton(onClick = { pick = 1 }, modifier = Modifier.weight(1f)) {
            Text(Languages.nameOf(target), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    when (pick) {
        0 -> LanguagePickerDialog(source, includeAuto, models, { pick = null }) { onSource(it); pick = null }
        1 -> LanguagePickerDialog(target, false, models, { pick = null }) { onTarget(it); pick = null }
    }
}
