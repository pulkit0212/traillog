package dev.pulkit.traillog.core

import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory backend with synthetic data, so the demo runs without a server or an API key.
 * It enforces the same version check a real backend would. Its state resets with the process.
 */
class FakeTrailApi(
    private val now: () -> Long,
    private val latencyMs: Long = 600,
    seed: List<RemoteReport> = sampleReports(now()),
) : TrailApi {

    /** Demo switch: set to false to make every call fail as if there were no signal. */
    val online = MutableStateFlow(true)

    private val mutex = Mutex()
    private val rows = seed.associateBy { it.id }.toMutableMap()

    override suspend fun fetchAll(): List<RemoteReport> = request { rows.values.toList() }

    override suspend fun push(report: Report, baseVersion: Long): PushResult = request {
        val current = rows[report.id]
        if (current != null && current.version != baseVersion) {
            PushResult.Conflict(current)
        } else {
            val version = baseVersion + 1
            rows[report.id] = RemoteReport(
                id = report.id,
                trail = report.trail,
                note = report.note,
                severity = report.severity,
                resolved = report.resolved,
                editedAt = report.editedAt,
                version = version,
            )
            PushResult.Accepted(version)
        }
    }

    /** Demo switch: another ranger flips the resolved flag directly on the server. */
    suspend fun simulateTeammateEdit(id: String) = mutex.withLock {
        rows[id]?.let {
            rows[id] = it.copy(resolved = !it.resolved, editedAt = now(), version = it.version + 1)
        }
    }

    private suspend fun <T> request(block: () -> T): T {
        delay(latencyMs)
        if (!online.value) throw IOException("No connection")
        return mutex.withLock { block() }
    }
}

private const val HOUR = 3_600_000L

fun sampleReports(now: Long): List<RemoteReport> = listOf(
    RemoteReport("seed-1", "Heron Loop", "Fallen birch across the path near marker 4", Severity.HIGH, false, now - 2 * HOUR, 1),
    RemoteReport("seed-2", "Quarry Ridge", "Loose handrail on the upper steps", Severity.MEDIUM, false, now - 5 * HOUR, 1),
    RemoteReport("seed-3", "Mossy Creek", "Boardwalk slippery after rain", Severity.LOW, false, now - 26 * HOUR, 1),
    RemoteReport("seed-4", "Heron Loop", "Trail sign repainted at the north gate", Severity.LOW, true, now - 50 * HOUR, 1),
)
