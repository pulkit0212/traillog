package dev.pulkit.traillog.core

import kotlinx.coroutines.flow.Flow

/** Asks the platform to sync when it can. On Android this is WorkManager. */
fun interface SyncScheduler {
    fun requestSync()
}

/**
 * Entry point for the UI. Writes finish as soon as the local database has them; the network is
 * never on the path of a user action.
 */
class ReportRepository(
    private val store: ReportStore,
    private val syncEngine: SyncEngine,
    private val scheduler: SyncScheduler,
    private val now: () -> Long,
    private val newId: () -> String,
) {
    val reports: Flow<List<Report>> = store.observeAll()

    suspend fun add(trail: String, note: String, severity: Severity) {
        require(trail.isNotBlank() && note.isNotBlank()) { "Trail and note are required" }
        store.insert(
            Report(
                id = newId(),
                trail = trail.trim(),
                note = note.trim(),
                severity = severity,
                resolved = false,
                editedAt = now(),
                revision = 1,
                pending = true,
            ),
        )
        scheduler.requestSync()
    }

    suspend fun setResolved(id: String, resolved: Boolean) {
        store.setResolved(id, resolved, now())
        scheduler.requestSync()
    }

    suspend fun syncNow(): SyncResult = syncEngine.sync()
}
