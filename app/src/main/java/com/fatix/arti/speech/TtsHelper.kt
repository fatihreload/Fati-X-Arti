package com.fatix.arti.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.fatix.arti.data.Languages
import com.fatix.arti.data.SettingsRepository
import kotlinx.coroutines.flow.first
import java.util.Locale

enum class SpeakResult { OK, NOT_READY, LANGUAGE_UNAVAILABLE }

class TtsHelper(context: Context) {
    @Volatile private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(text: String, tag: String, rate: Float, volume: Float, voiceName: String?): SpeakResult {
        if (!ready) return SpeakResult.NOT_READY
        val locale = Locale.forLanguageTag(tag)
        val avail = tts.isLanguageAvailable(locale)
        if (avail == TextToSpeech.LANG_MISSING_DATA || avail == TextToSpeech.LANG_NOT_SUPPORTED) {
            return SpeakResult.LANGUAGE_UNAVAILABLE
        }
        tts.language = locale
        if (voiceName != null) {
            voicesFor(tag).firstOrNull { it.name == voiceName }?.let { tts.voice = it }
        }
        tts.setSpeechRate(rate)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "fatix-utt")
        return SpeakResult.OK
    }

    fun voicesFor(tag: String): List<Voice> = try {
        val lang = Locale.forLanguageTag(tag).language
        tts.voices?.filter { it.locale.language == lang }?.sortedBy { it.name } ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    fun stop() { tts.stop() }
}

/** Membaca teks memakai pengaturan kecepatan/volume/suara pengguna. */
class Speaker(private val settings: SettingsRepository, private val tts: TtsHelper) {
    /** @return pesan error untuk ditampilkan, atau null jika berhasil. */
    suspend fun speak(text: String, code: String): String? {
        if (text.isBlank()) return null
        val s = settings.settings.first()
        val lang = Languages.find(code)
        return when (tts.speak(text, lang?.speechTag ?: code, s.speechRate, s.volume, s.voices[code])) {
            SpeakResult.OK -> null
            SpeakResult.NOT_READY -> "Mesin suara (Text-to-Speech) belum siap. Coba lagi sebentar."
            SpeakResult.LANGUAGE_UNAVAILABLE ->
                "Suara bahasa ${Languages.nameOf(code)} belum tersedia di perangkat. Pasang data suaranya di Pengaturan Android > Teks ke ucapan."
        }
    }

    fun stop() = tts.stop()
}
