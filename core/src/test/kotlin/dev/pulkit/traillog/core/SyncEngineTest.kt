package dev.pulkit.traillog.core

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEngineTest {

    @Test
    fun `first sync downloads the server's reports`() = runBlocking {
        val store = InMemoryReportStore()
        val result = SyncEngine(store, api(remote("a"), remote("b"))).sync()

        assertEquals(SyncResult.Success(pushed = 0, conflicts = 0), result)
        assertEquals(setOf("a", "b"), store.all().map { it.id }.toSet())
        assertTrue(store.all().none { it.pending })
    }

    @Test
    fun `report created offline is uploaded once the connection returns`() = runBlocking {
        val store = InMemoryReportStore(local("new", pending = true))
        val api = api().apply { online.value = false }
        val engine = SyncEngine(store, api)

        assertEquals(SyncResult.Unreachable, engine.sync())
        assertTrue("an unsent row must stay pending", store["new"].pending)

        api.online.value = true
        assertEquals(SyncResult.Success(pushed = 1, conflicts = 0), engine.sync())
        assertFalse(store["new"].pending)
        assertEquals(listOf("new"), api.fetchAll().map { it.id })
    }

    @Test
    fun `newer local edit wins a conflict`() = runBlocking {
        val store = InMemoryReportStore(
            local("a", resolved = true, editedAt = 200, serverVersion = 1, pending = true),
        )
        val api = api(remote("a", editedAt = 150, version = 2))

        assertEquals(SyncResult.Success(pushed = 1, conflicts = 1), SyncEngine(store, api).sync())
        assertTrue(api.fetchAll().single().resolved)
        assertEquals(3, store["a"].serverVersion)
        assertFalse(store["a"].pending)
    }

    @Test
    fun `newer server edit wins a conflict`() = runBlocking {
        val store = InMemoryReportStore(
            local("a", resolved = true, editedAt = 100, serverVersion = 1, pending = true),
        )
        val api = api(remote("a", editedAt = 150, version = 2))

        SyncEngine(store, api).sync()

        assertFalse(store["a"].resolved)
        assertEquals(2, store["a"].serverVersion)
        assertFalse(store["a"].pending)
    }

    @Test
    fun `edit made while its upload is in flight is not lost`() = runBlocking {
        val store = InMemoryReportStore(local("a", editedAt = 100, revision = 1, pending = true))
        val api = PausingApi(api())
        val engine = SyncEngine(store, api)

        val sync = async { engine.sync() }
        api.pushStarted.await()
        store.setResolved("a", resolved = true, editedAt = 200)
        api.release.complete(Unit)
        sync.await()

        assertTrue("the second edit still has to be sent", store["a"].pending)
        assertTrue(store["a"].resolved)

        engine.sync()
        assertFalse(store["a"].pending)
        assertTrue(api.fetchAll().single().resolved)
    }

    @Test
    fun `retry after a lost response neither duplicates nor overwrites`() = runBlocking {
        val store = InMemoryReportStore(local("a", editedAt = 100, pending = true))
        val server = api()
        val engine = SyncEngine(store, LosesFirstResponse(server))

        assertEquals(SyncResult.Unreachable, engine.sync())
        assertTrue(store["a"].pending)

        engine.sync()
        assertFalse(store["a"].pending)
        assertEquals(1, server.fetchAll().size)
        assertEquals(1, server.fetchAll().single().version)
    }

    @Test
    fun `repeated conflict leaves a retryable pending edit`() = runBlocking {
        val store = InMemoryReportStore(
            local("a", resolved = true, editedAt = 200, serverVersion = 1, pending = true),
        )
        val server = api(remote("a", editedAt = 150, version = 2))
        val engine = SyncEngine(store, ConflictsOnRetryApi(server))

        assertEquals(SyncResult.PendingChanges, engine.sync())
        assertTrue(store["a"].pending)
        assertTrue(store["a"].resolved)

        assertEquals(SyncResult.Success(pushed = 1, conflicts = 1), engine.sync())
        assertFalse(store["a"].pending)
        assertTrue(server.fetchAll().single().resolved)
    }

    private class ConflictsOnRetryApi(private val real: FakeTrailApi) : TrailApi by real {
        private var pushes = 0

        override suspend fun push(report: Report, baseVersion: Long): PushResult {
            pushes++
            if (pushes == 2) real.simulateTeammateEdit(report.id)
            return real.push(report, baseVersion)
        }
    }

    private fun api(vararg seed: RemoteReport) =
        FakeTrailApi(now = { 0 }, latencyMs = 0, seed = seed.toList())

    /** Holds the first upload open so a test can edit the row underneath it. */
    private class PausingApi(private val real: TrailApi) : TrailApi by real {
        val pushStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        override suspend fun push(report: Report, baseVersion: Long): PushResult {
            pushStarted.complete(Unit)
            release.await()
            return real.push(report, baseVersion)
        }
    }

    /** The server applies the first upload, but the client never hears back. */
    private class LosesFirstResponse(private val real: TrailApi) : TrailApi by real {
        private var lost = false

        override suspend fun push(report: Report, baseVersion: Long): PushResult {
            val result = real.push(report, baseVersion)
            if (!lost) {
                lost = true
                throw IOException("Response lost")
            }
            return result
        }
    }
}
