package com.fatix.arti

import android.app.Application
import androidx.room.Room
import com.fatix.arti.data.SettingsRepository
import com.fatix.arti.database.AppDatabase
import com.fatix.arti.database.HistoryDao
import com.fatix.arti.offline.ModelManager
import com.fatix.arti.speech.Speaker
import com.fatix.arti.speech.TtsHelper
import com.fatix.arti.translation.LanguageDetector
import com.fatix.arti.translation.MlKitTranslationEngine
import com.fatix.arti.translation.TranslationEngine

/** Container sederhana (service locator). Mesin terjemah dipisah lewat interface [TranslationEngine]. */
class AppContainer(app: Application) {
    val settings = SettingsRepository(app)
    private val db: AppDatabase = Room.databaseBuilder(app, AppDatabase::class.java, "fatix_arti.db").build()
    val history: HistoryDao = db.historyDao()
    val models = ModelManager()
    val engine: TranslationEngine = MlKitTranslationEngine()
    val detector = LanguageDetector()
    val tts = TtsHelper(app)
    val speaker = Speaker(settings, tts)
}

class FatiXApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
