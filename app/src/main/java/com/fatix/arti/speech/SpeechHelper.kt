package com.fatix.arti.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Speech-to-Text. Pada Android 12+ memakai pengenal suara ON-DEVICE (tidak pernah ke server).
 * Pada Android 8-11 tidak ada API on-device yang bisa dipastikan: aplikasi meminta mode offline
 * (EXTRA_PREFER_OFFLINE) dan pengguna diberi tahu lewat [availabilityNote].
 */
class SpeechHelper(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    val isOnDevice: Boolean
        get() = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun availabilityNote(): String = when {
        isOnDevice -> "Pengenal suara on-device tersedia (offline penuh)."
        Build.VERSION.SDK_INT >= 31 ->
            "Pengenal suara on-device TIDAK tersedia di perangkat ini. Pasang paket suara offline di pengaturan layanan suara perangkat."
        SpeechRecognizer.isRecognitionAvailable(context) ->
            "Android 8-11: aplikasi meminta mode offline, tetapi sistem bisa memakai layanan online jika paket suara offline belum terpasang. Pasang paket suara offline bahasa Anda."
        else -> "Tidak ada layanan pengenalan suara di perangkat ini."
    }

    fun start(
        tag: String,
        onListening: () -> Unit,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onFailure: (String) -> Unit,
    ) {
        stop()
        val rec = when {
            isOnDevice -> SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            SpeechRecognizer.isRecognitionAvailable(context) -> SpeechRecognizer.createSpeechRecognizer(context)
            else -> { onFailure("Tidak ada layanan pengenalan suara di perangkat ini."); return }
        }
        recognizer = rec
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onListening()
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isBlank()) onFailure("Suara tidak terdengar jelas. Coba lagi.") else onFinal(text)
            }
            override fun onError(error: Int) {
                onFailure(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tidak ada suara yang dikenali. Coba lagi."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                            "Pengenal suara membutuhkan jaringan. Pasang paket suara offline untuk bahasa ini."
                        12, 13 -> "Bahasa ini belum tersedia untuk pengenalan suara offline. Pasang paket suara offline bahasa tersebut."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Pengenal suara sedang sibuk. Coba lagi."
                        else -> "Pengenalan suara gagal (kode $error)."
                    }
                )
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        rec.startListening(intent)
    }

    fun stop() {
        recognizer?.let { runCatching { it.stopListening(); it.destroy() } }
        recognizer = null
    }
}
