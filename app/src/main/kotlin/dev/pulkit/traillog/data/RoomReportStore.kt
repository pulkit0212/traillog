package dev.pulkit.traillog.data

import dev.pulkit.traillog.core.RemoteReport
import dev.pulkit.traillog.core.Report
import dev.pulkit.traillog.core.ReportStore
import dev.pulkit.traillog.core.toLocal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomReportStore(private val dao: ReportDao) : ReportStore {

    override fun observeAll(): Flow<List<Report>> =
        dao.observeAll().map { rows -> rows.map(ReportEntity::toModel) }

    override suspend fun pending(): List<Report> = dao.pending().map(ReportEntity::toModel)

    override suspend fun insert(report: Report) = dao.insert(report.toEntity())

    override suspend fun setResolved(id: String, resolved: Boolean, editedAt: Long) =
        dao.setResolved(id, resolved, editedAt)

    override suspend fun markPushed(id: String, pushedRevision: Long, serverVersion: Long) =
        dao.markPushed(id, pushedRevision, serverVersion)

    override suspend fun discardLocalEdit(remote: RemoteReport, ifRevision: Long) =
        dao.discardLocalEdit(remote.toLocal().toEntity(), ifRevision)

    override suspend fun applyRemote(remote: List<RemoteReport>) =
        dao.applyRemote(remote.map { it.toLocal().toEntity() })
}
