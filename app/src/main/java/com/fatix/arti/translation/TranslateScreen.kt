package com.fatix.arti.translation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.R
import com.fatix.arti.data.Languages
import com.fatix.arti.ui.components.*

@Composable
fun TranslateScreen(onOpenCamera: () -> Unit, onOpenModels: () -> Unit, vm: TranslateViewModel = viewModel()) {
    val ui by vm.ui.collectAsState()
    val models by vm.models.collectAsState()
    val ctx = LocalContext.current

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.startListening() else vm.setMessage("Izin mikrofon diperlukan untuk input suara.")
    }
    fun onMic() {
        if (ui.listening) { vm.stopListening(); return }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startListening()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_fatix), contentDescription = "Logo Fati-X Arti", modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Fati-X Arti", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Penerjemah offline", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        LangBar(ui.source, ui.target, true, models, ui.detected, vm::setSource, vm::setTarget, vm::swap)

        Card(shape = MaterialTheme.shapes.large, elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = ui.input, onValueChange = vm::setInput,
                    modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 10,
                    placeholder = { Text("Ketik atau tempel teks di sini…") },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::onMic) {
                        Icon(if (ui.listening) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = "Mikrofon", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onOpenCamera) { Icon(Icons.Filled.CameraAlt, contentDescription = "Kamera", tint = MaterialTheme.colorScheme.primary) }
                    if (ui.input.isNotEmpty()) IconButton(onClick = vm::clear) { Icon(Icons.Filled.Close, contentDescription = "Hapus") }
                    Spacer(Modifier.weight(1f))
                    Text("${ui.input.length} karakter", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ui.listening) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingDot(true); Spacer(Modifier.width(8.dp))
                        Text(if (ui.partial.isBlank()) "Mendengarkan…" else ui.partial, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Button(onClick = vm::translate, enabled = ui.input.isNotBlank() && !ui.loading, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
            if (ui.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onPrimary)
            else { Icon(Icons.Filled.Translate, null); Spacer(Modifier.width(8.dp)); Text("Terjemahkan", fontWeight = FontWeight.Bold) }
        }

        ui.message?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(12.dp)) {
                    Text(msg, style = MaterialTheme.typography.bodyMedium)
                    if (ui.missing.isNotEmpty()) TextButton(onClick = onOpenModels) { Text("Kelola Bahasa Offline") }
                }
            }
        }

        if (ui.output.isNotBlank()) {
            Card(shape = MaterialTheme.shapes.large, elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text(Languages.nameOf(ui.target), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    SelectionContainer { Text(ui.output, style = MaterialTheme.typography.titleMedium) }
                    if (ui.pivot) {
                        Spacer(Modifier.height(8.dp))
                        Text("Catatan: pasangan bahasa ini diterjemahkan melalui bahasa Inggris, sehingga ketepatannya bisa lebih rendah.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row {
                        IconButton(onClick = vm::speakOutput) { Icon(Icons.AutoMirrored.Filled.VolumeUp, "Bacakan") }
                        IconButton(onClick = { copyToClipboard(ctx, ui.output) }) { Icon(Icons.Filled.ContentCopy, "Salin") }
                        IconButton(onClick = { shareText(ctx, ui.output) }) { Icon(Icons.Filled.Share, "Bagikan") }
                        IconButton(onClick = vm::toggleFavorite) {
                            Icon(if (ui.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Favorit", tint = if (ui.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        Text("Semua terjemahan diproses di perangkat. Teks Anda tidak dikirim ke server.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
