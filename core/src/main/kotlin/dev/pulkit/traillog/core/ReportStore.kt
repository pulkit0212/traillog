package dev.pulkit.traillog.core

import kotlinx.coroutines.flow.Flow

/**
 * Local database, and the only source the UI reads from.
 *
 * Every write that depends on the row's current state is one atomic operation, because the user
 * can edit a row at any moment while a sync is running.
 */
interface ReportStore {
    fun observeAll(): Flow<List<Report>>

    suspend fun pending(): List<Report>

    /** Inserts a new report that has never been uploaded. */
    suspend fun insert(report: Report)

    /** Sets the resolved flag, bumps the revision and marks the row pending. */
    suspend fun setResolved(id: String, resolved: Boolean, editedAt: Long)

    /**
     * Records that the server accepted [pushedRevision] as [serverVersion].
     * The row stays pending if the user has edited it since that revision was read.
     */
    suspend fun markPushed(id: String, pushedRevision: Long, serverVersion: Long)

    /** Replaces a pending row with the server's copy, unless it was edited after [ifRevision]. */
    suspend fun discardLocalEdit(remote: RemoteReport, ifRevision: Long)

    /** Inserts or updates rows from the server. Skips pending rows and stale versions. */
    suspend fun applyRemote(remote: List<RemoteReport>)
}
