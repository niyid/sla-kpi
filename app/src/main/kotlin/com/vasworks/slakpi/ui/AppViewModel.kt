package com.vasworks.slakpi.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.data.local.OutboxDao
import com.vasworks.slakpi.data.prefs.AppSettings
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.repo.AuthRepository
import com.vasworks.slakpi.data.sync.SyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: AuthRepository, outbox: OutboxDao, settingsStore: SettingsStore, private val sync: SyncManager
) : ViewModel() {
    val session = auth.session
    val pending: StateFlow<Int> = outbox.observePendingCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val failed: StateFlow<Int> = outbox.observeFailedCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val settings: StateFlow<AppSettings> = settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun syncNow() = sync.requestSync()
    suspend fun logout(force: Boolean): Int = auth.logout(force)
}
