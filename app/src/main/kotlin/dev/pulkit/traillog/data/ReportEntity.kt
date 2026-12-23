package dev.pulkit.traillog.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.pulkit.traillog.core.Report
import dev.pulkit.traillog.core.Severity

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val trail: String,
    val note: String,
    val severity: Severity,
    val resolved: Boolean,
    val editedAt: Long,
    val serverVersion: Long,
    val revision: Long,
    val pending: Boolean,
)

fun ReportEntity.toModel() =
    Report(id, trail, note, severity, resolved, editedAt, serverVersion, revision, pending)

fun Report.toEntity() =
    ReportEntity(id, trail, note, severity, resolved, editedAt, serverVersion, revision, pending)
