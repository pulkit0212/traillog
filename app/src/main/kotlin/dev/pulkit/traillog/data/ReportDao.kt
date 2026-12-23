package dev.pulkit.traillog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ReportDao {

    @Query("SELECT * FROM reports ORDER BY resolved ASC, editedAt DESC")
    abstract fun observeAll(): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE pending = 1 ORDER BY editedAt ASC")
    abstract suspend fun pending(): List<ReportEntity>

    @Insert
    abstract suspend fun insert(report: ReportEntity)

    @Query(
        """
        UPDATE reports
        SET resolved = :resolved, editedAt = :editedAt, revision = revision + 1, pending = 1
        WHERE id = :id
        """,
    )
    abstract suspend fun setResolved(id: String, resolved: Boolean, editedAt: Long)

    /** One statement, so an edit can't slip in between checking the revision and clearing the flag. */
    @Query(
        """
        UPDATE reports
        SET serverVersion = :serverVersion, pending = (revision != :pushedRevision)
        WHERE id = :id
        """,
    )
    abstract suspend fun markPushed(id: String, pushedRevision: Long, serverVersion: Long)

    @Transaction
    open suspend fun discardLocalEdit(serverCopy: ReportEntity, ifRevision: Long) {
        val local = find(serverCopy.id) ?: return
        if (local.revision == ifRevision) upsert(serverCopy.copy(revision = local.revision))
    }

    @Transaction
    open suspend fun applyRemote(serverCopies: List<ReportEntity>) {
        serverCopies.forEach { incoming ->
            val local = find(incoming.id)
            when {
                local == null -> upsert(incoming)
                local.pending || local.serverVersion >= incoming.serverVersion -> Unit
                else -> upsert(incoming.copy(revision = local.revision))
            }
        }
    }

    @Query("SELECT * FROM reports WHERE id = :id")
    protected abstract suspend fun find(id: String): ReportEntity?

    @Upsert
    protected abstract suspend fun upsert(report: ReportEntity)
}
