package com.fatix.arti.camera

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fatix.arti.FatiXApp
import com.fatix.arti.data.Keys
import com.fatix.arti.data.Languages
import com.fatix.arti.database.HistoryEntity
import com.fatix.arti.offline.ModelManager
import com.fatix.arti.ui.components.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

data class CameraUi(
    val source: String = Languages.AUTO,
    val target: String = "en",
    val detected: String? = null,
    val ocrText: String = "",
    val translated: String = "",
    val busy: Boolean = false,
    val message: String? = null,
    val missing: Boolean = false,
)

class CameraViewModel(private val app: Application) : AndroidViewModel(app) {
    private val c = (app as FatiXApp).container
    private val _ui = MutableStateFlow(CameraUi())
    val ui = _ui.asStateFlow()
    val models = c.models.states

    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val chinese by lazy { TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()) }
    private val japanese by lazy { TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()) }
    private val korean by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }
    private val devanagari by lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }

    init {
        viewModelScope.launch { val s = c.settings.settings.first(); _ui.update { it.copy(source = s.source, target = s.target) } }
        c.models.refresh()
    }

    fun setSource(code: String) { _ui.update { it.copy(source = code, detected = null) }; viewModelScope.launch { c.settings.set(Keys.SOURCE, code) } }
    fun setTarget(code: String) { _ui.update { it.copy(target = code) }; viewModelScope.launch { c.settings.set(Keys.TARGET, code) } }
    fun swap() {
        val st = _ui.value
        val t = if (st.source == Languages.AUTO) (st.detected ?: return) else st.source
        setSource(st.target); setTarget(t)
    }
    fun reset() = _ui.update { it.copy(ocrText = "", translated = "", message = null, detected = null, missing = false) }
    fun setMessage(m: String?) = _ui.update { it.copy(message = m) }
    fun speak() { val st = _ui.value; viewModelScope.launch { c.speaker.speak(st.translated, st.target)?.let { setMessage(it) } } }

    private fun recognizersFor(source: String): List<TextRecognizer> = when (source) {
        "zh" -> listOf(chinese)
        "ja" -> listOf(japanese)
        "ko" -> listOf(korean)
        "hi", "mr" -> listOf(devanagari)
        Languages.AUTO -> listOf(latin, chinese, japanese, korean, devanagari)
        else -> listOf(latin)
    }

    fun process(uri: Uri) {
        val st = _ui.value
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, message = null, ocrText = "", translated = "", missing = false) }
            try {
                val image = InputImage.fromFilePath(app, uri)
                var best = ""
                for (r in recognizersFor(st.source)) {
                    val t = r.process(image).await().text.trim()
                    if (t.length > best.length) best = t
                    if (st.source == Languages.AUTO && best.length >= 8) break
                }
                if (best.isBlank()) { _ui.update { it.copy(busy = false, message = "Tidak ada tulisan yang terdeteksi. Coba foto yang lebih jelas atau pilih bahasa sumber yang sesuai.") }; return@launch }
                _ui.update { it.copy(ocrText = best) }
                var src = st.source
                var detected: String? = null
                if (src == Languages.AUTO) {
                    detected = try { c.detector.detect(best) } catch (e: Exception) { null }
                    if (detected == null) { _ui.update { it.copy(busy = false, message = "Bahasa tulisan tidak terdeteksi. Pilih bahasa sumber secara manual.") }; return@launch }
                    src = detected
                }
                c.models.refreshNow()
                val missing = ModelManager.required(src, st.target).filter { !c.models.isReady(it) }
                if (missing.isNotEmpty()) {
                    _ui.update { it.copy(busy = false, detected = detected, missing = true, message = "Model belum siap offline: ${missing.joinToString { n -> Languages.nameOf(n) }}.") }
                    return@launch
                }
                val out = c.engine.translate(best, src, st.target)
                c.history.insert(HistoryEntity(sourceText = best, translatedText = out, sourceLang = src, targetLang = st.target, createdAt = System.currentTimeMillis()))
                _ui.update { it.copy(busy = false, translated = out, detected = detected) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, message = "Gagal memproses gambar: ${e.message}") }
            }
        }
    }

    override fun onCleared() { listOf(latin, chinese, japanese, korean, devanagari).forEach { runCatching { it.close() } }; super.onCleared() }
}

@Composable
fun CameraScreen(onOpenModels: () -> Unit, vm: CameraViewModel = viewModel()) {
    val ui by vm.ui.collectAsState()
    val models by vm.models.collectAsState()
    val ctx = LocalContext.current
    var hasCamera by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.process(uri) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val showResult = ui.ocrText.isNotBlank() || ui.busy

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Kamera", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        LangBar(ui.source, ui.target, true, models, ui.detected, vm::setSource, vm::setTarget, vm::swap)

        if (!showResult) {
            if (hasCamera) {
                Box(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large)) {
                    CameraPreview(imageCapture)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.size(52.dp)) { Icon(Icons.Filled.PhotoLibrary, "Galeri") }
                    FilledIconButton(
                        onClick = {
                            val file = File(ctx.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
                            imageCapture.takePicture(
                                ImageCapture.OutputFileOptions.Builder(file).build(),
                                ContextCompat.getMainExecutor(ctx),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(output: ImageCapture.OutputFileResults) { vm.process(Uri.fromFile(file)) }
                                    override fun onError(exc: ImageCaptureException) { vm.setMessage("Gagal mengambil gambar: ${exc.message}") }
                                },
                            )
                        },
                        modifier = Modifier.size(72.dp), shape = CircleShape,
                    ) { Icon(Icons.Filled.CameraAlt, "Ambil gambar", Modifier.size(32.dp)) }
                    Spacer(Modifier.size(52.dp))
                }
            } else {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Izin kamera diperlukan untuk memindai tulisan.", modifier = Modifier.padding(16.dp))
                    Button(onClick = { camPerm.launch(Manifest.permission.CAMERA) }) { Text("Izinkan kamera") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Pilih dari galeri") }
                }
            }
            ui.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (ui.ocrText.isNotBlank()) Card(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Teks asli", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        SelectionContainer { Text(ui.ocrText) }
                    }
                }
                if (ui.translated.isNotBlank()) Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Terjemahan (${Languages.nameOf(ui.target)})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        SelectionContainer { Text(ui.translated, fontWeight = FontWeight.SemiBold) }
                        Row {
                            IconButton(onClick = vm::speak) { Icon(Icons.AutoMirrored.Filled.VolumeUp, "Bacakan") }
                            IconButton(onClick = { copyToClipboard(ctx, ui.translated) }) { Icon(Icons.Filled.ContentCopy, "Salin") }
                            IconButton(onClick = { shareText(ctx, ui.translated) }) { Icon(Icons.Filled.Share, "Bagikan") }
                        }
                    }
                }
                ui.message?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    if (ui.missing) TextButton(onClick = onOpenModels) { Text("Kelola Bahasa Offline") }
                }
            }
            OutlinedButton(onClick = vm::reset, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text("Pindai lagi") }
        }
    }
}

@Composable
private fun CameraPreview(imageCapture: ImageCapture) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val view = PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                } catch (e: Exception) { /* kamera tidak tersedia */ }
            }, ContextCompat.getMainExecutor(ctx))
            view
        },
    )
}
