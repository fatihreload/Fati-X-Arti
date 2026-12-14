package com.fatix.arti.translation

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.fatix.arti.data.Languages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Antarmuka mesin penerjemah. UI hanya bergantung pada interface ini, sehingga mesin
 * (mis. NLLB-200 + ONNX Runtime) bisa diganti tanpa mengubah layar/ViewModel.
 */
interface TranslationEngine {
    suspend fun translate(text: String, source: String, target: String): String
    fun close()
}

/** Mesin NMT on-device (ML Kit). Tidak memanggil unduhan model: model harus sudah ada (lihat ModelManager). */
class MlKitTranslationEngine : TranslationEngine {
    private val clients = ConcurrentHashMap<String, Translator>()

    private fun client(source: String, target: String): Translator =
        clients.getOrPut("$source>$target") {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build()
            )
        }

    override suspend fun translate(text: String, source: String, target: String): String {
        if (source == target) return text
        val translator = client(source, target)
        return withContext(Dispatchers.Default) {
            val lines = ArrayList<String>()
            for (chunks in splitForTranslation(text)) {
                val parts = ArrayList<String>()
                for (chunk in chunks) parts += translator.translate(chunk).await()
                lines += parts.joinToString(" ")
            }
            lines.joinToString("\n")
        }
    }

    override fun close() {
        clients.values.forEach { it.close() }
        clients.clear()
    }
}

/** Deteksi bahasa on-device (model sudah ikut di dalam APK). */
class LanguageDetector {
    private val client = LanguageIdentification.getClient()

    /** @return kode bahasa yang didukung aplikasi, atau null jika tidak dapat ditentukan/didukung. */
    suspend fun detect(text: String): String? {
        val tag = client.identifyLanguage(text.take(500)).await()
        if (tag == "und") return null
        return Languages.normalize(tag)
    }
}
