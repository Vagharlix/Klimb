package com.klimb

import android.app.Application
import android.util.Log
import com.klimb.data.Backups
import com.klimb.data.KlimbDatabase
import com.klimb.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KlimbApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var backups: Backups
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this, KlimbDatabase.create(this))
        backups = Backups(this, repository)
        appScope.launch {
            try {
                repository.seedIfNeeded()
                backups.startAutoSave(appScope)
            } catch (e: Exception) {
                Log.e("Klimb", "Loading the exercise library failed", e)
            }
        }
    }
}
