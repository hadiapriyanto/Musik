package com.example

import android.app.Application
import com.example.audio.LocalAudioImporter
import com.example.data.local.AlunanDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.OfflineDownloadManager

class AppContainer(application: Application) {
    val database: AlunanDatabase = AlunanDatabase.getInstance(application)
    val trackDao = database.trackDao()
    val preferencesRepository = PreferencesRepository(application)
    val downloadManager = OfflineDownloadManager(application, trackDao)
    val localAudioImporter = LocalAudioImporter(application)
}

class AlunanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
