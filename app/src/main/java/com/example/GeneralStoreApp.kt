package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.remote.FirestoreSyncClient
import com.example.data.repository.StoreRepository
import com.example.sync.SyncScheduler

class GeneralStoreApp : Application() {
    lateinit var repository: StoreRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val syncClient = FirestoreSyncClient(this)
        val preferences = AppPreferences(this)
        repository = StoreRepository(this, database, syncClient, preferences)

        SyncScheduler.schedulePeriodic(this)
    }
}
