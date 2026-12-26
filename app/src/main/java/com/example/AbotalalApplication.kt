package com.example

import android.app.Application
import com.example.backup.BackupManager
import com.example.data.db.AppDatabase
import com.example.data.repository.AbotalalRepository
import com.example.media.LocalStorageManager
import com.example.media.StreamValidator
import com.example.mikrotik.MikroTikClient
import com.example.network.NetworkInfoProvider
import com.example.security.SecurityManager
import com.example.server.LocalStreamingServer
import com.example.server.ScreenBroadcastManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AbotalalApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.getInstance(this) }
    val repository by lazy { AbotalalRepository(database) }
    val securityManager by lazy { SecurityManager(this) }
    val storageManager by lazy { LocalStorageManager(this, securityManager) }
    val networkInfoProvider by lazy { NetworkInfoProvider(this) }
    val mikroTikClient by lazy { MikroTikClient() }
    val streamValidator by lazy { StreamValidator() }
    val backupManager by lazy { BackupManager(this, repository, storageManager) }
    val screenBroadcastManager by lazy { ScreenBroadcastManager(this) }
    val streamingServer by lazy {
        LocalStreamingServer(
            context = this,
            repository = repository,
            storageManager = storageManager,
            securityManager = securityManager,
            networkInfoProvider = networkInfoProvider,
            screenBroadcastManager = screenBroadcastManager
        )
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureInitialized()
        }
    }
}
