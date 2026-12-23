package dev.pulkit.traillog.core

/** Remote API. Implementations throw [java.io.IOException] when the server can't be reached. */
interface TrailApi {
    suspend fun fetchAll(): List<RemoteReport>

    /**
     * Uploads [report]. The server accepts it only if its current version equals [baseVersion].
     * This is optimistic concurrency, the same idea as HTTP `If-Match` with an ETag.
     */
    suspend fun push(report: Report, baseVersion: Long): PushResult
}

sealed interface PushResult {
    data class Accepted(val version: Long) : PushResult
    data class Conflict(val current: RemoteReport) : PushResult
}
