package com.fatix.arti.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val theme: String = "system",          // system | light | dark
    val speechRate: Float = 1f,
    val volume: Float = 1f,
    val autoSpeak: Boolean = true,
    val source: String = Languages.AUTO,
    val target: String = "en",
    val convA: String = "id",
    val convB: String = "en",
    val voices: Map<String, String> = emptyMap(), // kode bahasa -> nama suara TTS
)

object Keys {
    val THEME = stringPreferencesKey("theme")
    val RATE = floatPreferencesKey("speech_rate")
    val VOLUME = floatPreferencesKey("volume")
    val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
    val SOURCE = stringPreferencesKey("source")
    val TARGET = stringPreferencesKey("target")
    val CONV_A = stringPreferencesKey("conv_a")
    val CONV_B = stringPreferencesKey("conv_b")
    const val VOICE_PREFIX = "voice_"
    fun voice(code: String) = stringPreferencesKey(VOICE_PREFIX + code)
}

class SettingsRepository(private val context: Context) {
    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            theme = p[Keys.THEME] ?: d.theme,
            speechRate = p[Keys.RATE] ?: d.speechRate,
            volume = p[Keys.VOLUME] ?: d.volume,
            autoSpeak = p[Keys.AUTO_SPEAK] ?: d.autoSpeak,
            source = p[Keys.SOURCE] ?: d.source,
            target = p[Keys.TARGET] ?: d.target,
            convA = p[Keys.CONV_A] ?: d.convA,
            convB = p[Keys.CONV_B] ?: d.convB,
            voices = p.asMap()
                .filterKeys { it.name.startsWith(Keys.VOICE_PREFIX) }
                .mapKeys { it.key.name.removePrefix(Keys.VOICE_PREFIX) }
                .mapValues { it.value.toString() },
        )
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    suspend fun setVoice(code: String, voiceName: String?) {
        context.dataStore.edit {
            if (voiceName == null) it.remove(Keys.voice(code)) else it[Keys.voice(code)] = voiceName
        }
    }
}
