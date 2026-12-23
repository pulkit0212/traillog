package dev.pulkit.traillog.core

enum class Severity { LOW, MEDIUM, HIGH }

/**
 * A trail-condition report as the app sees it.
 *
 * @property editedAt wall-clock time of the last content edit. Decides who wins a conflict.
 * @property serverVersion version of the server copy this row is based on; 0 = never uploaded.
 * @property revision local edit counter. Detects edits made while an upload is in flight.
 * @property pending true while this row holds changes the server has not acknowledged.
 */
data class Report(
    val id: String,
    val trail: String,
    val note: String,
    val severity: Severity,
    val resolved: Boolean,
    val editedAt: Long,
    val serverVersion: Long = 0,
    val revision: Long = 0,
    val pending: Boolean = false,
)

/** The server's copy of a report. It knows nothing about local sync bookkeeping. */
data class RemoteReport(
    val id: String,
    val trail: String,
    val note: String,
    val severity: Severity,
    val resolved: Boolean,
    val editedAt: Long,
    val version: Long,
)

fun RemoteReport.toLocal(revision: Long = 0) = Report(
    id = id,
    trail = trail,
    note = note,
    severity = severity,
    resolved = resolved,
    editedAt = editedAt,
    serverVersion = version,
    revision = revision,
    pending = false,
)
