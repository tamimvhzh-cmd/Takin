package com.example

import android.app.Application
import com.example.cloud.CloudUploadManager
import com.example.data.AppDatabase
import com.example.data.HistoryRepository
import com.example.data.SettingsDataStore
import com.example.server.LocalHttpServer
import com.example.util.FileInspector

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val repository: HistoryRepository by lazy {
        HistoryRepository(database.sharedLinkDao(), database.activityEventDao())
    }
    val settingsStore: SettingsDataStore by lazy { SettingsDataStore(application) }
    val fileInspector: FileInspector by lazy { FileInspector(application) }
    val cloudUploader: CloudUploadManager by lazy { CloudUploadManager(application) }
    val httpServer: LocalHttpServer by lazy { LocalHttpServer(application, repository) }
}

class TamimApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
