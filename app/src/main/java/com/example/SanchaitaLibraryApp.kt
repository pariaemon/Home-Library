package com.example

import android.app.Application
import com.example.data.local.LibraryDatabase
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.LibraryRepository
import com.example.data.storage.CoverImageManager

class AppContainer(application: Application) {
    val database: LibraryDatabase by lazy {
        LibraryDatabase.getInstance(application)
    }
    val coverImageManager: CoverImageManager by lazy {
        CoverImageManager(application)
    }
    val themePreferences: ThemePreferences by lazy {
        ThemePreferences(application)
    }
    val repository: LibraryRepository by lazy {
        LibraryRepository(
            context = application,
            dao = database.libraryDao(),
            coverImageManager = coverImageManager,
            themePreferences = themePreferences
        )
    }
}

class SanchaitaLibraryApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
