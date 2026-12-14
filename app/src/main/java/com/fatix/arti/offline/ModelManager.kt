package com.fatix.arti.offline

import com.fatix.arti.data.Languages
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

enum class ModelStatus { NOT_DOWNLOADED, DOWNLOADING, READY, ERROR }
data class ModelState(val status: ModelStatus = ModelStatus.NOT_DOWNLOADED, val error: String? = null)

/**
 * Mengelola model bahasa di penyimpanan aplikasi. Status "READY" hanya diberikan jika
 * model benar-benar dilaporkan terunduh oleh sistem (bukan asumsi).
 */
class ModelManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager = RemoteModelManager.getInstance()
    private val _states = MutableStateFlow<Map<String, ModelState>>(
        Languages.all.associate { it.code to ModelState() }
    )
    val states: StateFlow<Map<String, ModelState>> = _states.asStateFlow()

    init { refresh() }

    fun isReady(code: String) = _states.value[code]?.status == ModelStatus.READY

    fun refresh() { scope.launch { refreshNow() } }

    suspend fun refreshNow() {
        try {
            val ready = manager.getDownloadedModels(TranslateRemoteModel::class.java).await()
                .map { it.language }.toSet()
            _states.update { cur ->
                Languages.all.associate { l ->
                    val old = cur[l.code]
                    l.code to when {
                        old?.status == ModelStatus.DOWNLOADING -> old
                        l.code in ready -> ModelState(ModelStatus.READY)
                        else -> ModelState(ModelStatus.NOT_DOWNLOADED)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { /* biarkan status terakhir */ }
    }

    private fun set(code: String, st: ModelState) = _states.update { it + (code to st) }

    fun download(code: String, wifiOnly: Boolean) {
        if (_states.value[code]?.status == ModelStatus.DOWNLOADING) return
        set(code, ModelState(ModelStatus.DOWNLOADING))
        scope.launch {
            try {
                val cond = DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
                manager.download(TranslateRemoteModel.Builder(code).build(), cond).await()
                set(code, ModelState(ModelStatus.READY))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                set(code, ModelState(ModelStatus.ERROR, e.message ?: "Unduhan gagal. Periksa koneksi internet."))
            }
        }
    }

    fun delete(code: String) {
        scope.launch {
            try {
                manager.deleteDownloadedModel(TranslateRemoteModel.Builder(code).build()).await()
                set(code, ModelState(ModelStatus.NOT_DOWNLOADED))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                set(code, ModelState(ModelStatus.ERROR, e.message ?: "Gagal menghapus model."))
            }
        }
    }

    /** Bahasa yang model-nya diperlukan untuk pasangan ini (non-Inggris ↔ non-Inggris memakai pivot Inggris). */
    companion object {
        fun required(source: String, target: String): Set<String> =
            buildSet { add(source); add(target); if (source != "en" && target != "en") add("en") }

        fun isPivot(source: String, target: String) = source != "en" && target != "en" && source != target
    }
}
