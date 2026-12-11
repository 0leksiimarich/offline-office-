package com.example

import android.app.Application
import com.example.data.local.OfflineOfficeDatabase
import com.example.data.settings.SettingsRepository
import com.example.data.storage.OfficeRepository

class OfflineOfficeApp : Application() {
    val database: OfflineOfficeDatabase by lazy {
        OfflineOfficeDatabase.getInstance(this)
    }

    val repository: OfficeRepository by lazy {
        OfficeRepository(this, database.documentDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }
}
