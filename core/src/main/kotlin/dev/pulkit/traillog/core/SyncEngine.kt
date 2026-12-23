package dev.pulkit.traillog.core

import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface SyncResult {
    data class Success(val pushed: Int, val conflicts: Int) : SyncResult

    /** Nothing was lost. Unsent rows stay pending for the next attempt. */
    data object Unreachable : SyncResult

    /** At least one edit remains pending; the scheduler should retry with backoff. */
    data object PendingChanges : SyncResult
}

/**
 * Pushes local changes, then pulls the server's state.
 *
 * Safe to cancel or repeat at any point: ids are created on the client, uploads carry the version
 * they are based on, and a row stops being pending only after the server has acknowledged it.
 */
class SyncEngine(
    private val store: ReportStore,
    private val api: TrailApi,
) {
    // The background worker and the refresh button can both start a sync.
    private val mutex = Mutex()

    suspend fun sync(): SyncResult = mutex.withLock {
        try {
            val pending = store.pending()
            val conflicts = pending.count { push(it) }
            store.applyRemote(api.fetchAll())
            if (store.pending().isEmpty()) {
                SyncResult.Success(pushed = pending.size, conflicts = conflicts)
            } else {
                SyncResult.PendingChanges
            }
        } catch (e: IOException) {
            SyncResult.Unreachable
        }
    }

    /** Uploads one report and returns true if it hit a conflict. */
    private suspend fun push(local: Report): Boolean =
        when (val result = api.push(local, local.serverVersion)) {
            is PushResult.Accepted -> {
                store.markPushed(local.id, local.revision, result.version)
                false
            }
            is PushResult.Conflict -> {
                resolve(local, result.current)
                true
            }
        }

    /**
     * The latest edit wins, and a tie goes to the server. The tie also covers a lost response:
     * the server already holds our exact edit, so accepting its copy changes nothing.
     */
    private suspend fun resolve(local: Report, remote: RemoteReport) {
        if (local.editedAt <= remote.editedAt) {
            store.discardLocalEdit(remote, ifRevision = local.revision)
            return
        }
        // Retry once on top of the version we just learned about. If the server changed yet
        // again, the row stays pending and the next sync picks it up.
        val retry = api.push(local, remote.version)
        if (retry is PushResult.Accepted) {
            store.markPushed(local.id, local.revision, retry.version)
        }
    }
}
