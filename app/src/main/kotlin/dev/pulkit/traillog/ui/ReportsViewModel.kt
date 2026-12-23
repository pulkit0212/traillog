package dev.pulkit.traillog.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pulkit.traillog.core.FakeTrailApi
import dev.pulkit.traillog.core.Report
import dev.pulkit.traillog.core.ReportRepository
import dev.pulkit.traillog.core.Severity
import dev.pulkit.traillog.core.SyncResult
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportsUiState(
    val loading: Boolean = true,
    val reports: List<Report> = emptyList(),
    val online: Boolean = true,
    val syncing: Boolean = false,
    val message: SyncMessage? = null,
) {
    val pendingCount: Int get() = reports.count { it.pending }
}

enum class SyncMessage { SAVED_ON_DEVICE, CONFLICT_RESOLVED }

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: ReportRepository,
    private val demoServer: FakeTrailApi,
) : ViewModel() {

    private data class SyncStatus(val syncing: Boolean = false, val message: SyncMessage? = null)

    private val syncStatus = MutableStateFlow(SyncStatus())

    val state: StateFlow<ReportsUiState> =
        combine(repository.reports, demoServer.online, syncStatus) { reports, online, sync ->
            ReportsUiState(
                loading = false,
                reports = reports,
                online = online,
                syncing = sync.syncing,
                message = sync.message,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

    init {
        refresh()
    }

    fun add(trail: String, note: String, severity: Severity) {
        viewModelScope.launch { repository.add(trail, note, severity) }
    }

    fun setResolved(id: String, resolved: Boolean) {
        viewModelScope.launch { repository.setResolved(id, resolved) }
    }

    fun refresh() {
        viewModelScope.launch {
            syncStatus.update { it.copy(syncing = true) }
            val message = when (val result = repository.syncNow()) {
                SyncResult.Unreachable, SyncResult.PendingChanges -> SyncMessage.SAVED_ON_DEVICE
                is SyncResult.Success ->
                    if (result.conflicts > 0) SyncMessage.CONFLICT_RESOLVED else null
            }
            syncStatus.value = SyncStatus(syncing = false, message = message)
        }
    }

    fun messageShown() = syncStatus.update { it.copy(message = null) }

    // Demo controls. They act on the fake server, not on app logic.

    fun setOnline(online: Boolean) {
        demoServer.online.value = online
        if (online) refresh()
    }

    fun simulateTeammateEdit() {
        val target = state.value.reports.firstOrNull { it.serverVersion > 0 } ?: return
        viewModelScope.launch { demoServer.simulateTeammateEdit(target.id) }
    }
}
