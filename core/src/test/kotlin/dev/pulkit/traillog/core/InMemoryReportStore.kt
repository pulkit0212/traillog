package dev.pulkit.traillog.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Test double that follows the [ReportStore] contract. Room's version is tested in :app. */
class InMemoryReportStore(vararg initial: Report) : ReportStore {
    private val rows = MutableStateFlow(initial.associateBy { it.id })

    operator fun get(id: String): Report = rows.value.getValue(id)
    fun all(): List<Report> = rows.value.values.toList()

    override fun observeAll(): Flow<List<Report>> = rows.map { it.values.toList() }
    override suspend fun pending() = rows.value.values.filter { it.pending }
    override suspend fun insert(report: Report) = rows.update { it + (report.id to report) }

    override suspend fun setResolved(id: String, resolved: Boolean, editedAt: Long) =
        change(id) {
            it.copy(resolved = resolved, editedAt = editedAt, revision = it.revision + 1, pending = true)
        }

    override suspend fun markPushed(id: String, pushedRevision: Long, serverVersion: Long) =
        change(id) {
            it.copy(serverVersion = serverVersion, pending = it.revision != pushedRevision)
        }

    override suspend fun discardLocalEdit(remote: RemoteReport, ifRevision: Long) =
        change(remote.id) { if (it.revision == ifRevision) remote.toLocal(it.revision) else it }

    override suspend fun applyRemote(remote: List<RemoteReport>) = rows.update { current ->
        current + remote.mapNotNull { incoming ->
            val local = current[incoming.id]
            val skip = local != null && (local.pending || local.serverVersion >= incoming.version)
            if (skip) null else incoming.id to incoming.toLocal(local?.revision ?: 0)
        }
    }

    private fun change(id: String, transform: (Report) -> Report) = rows.update { current ->
        current[id]?.let { current + (id to transform(it)) } ?: current
    }
}
