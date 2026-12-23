package dev.pulkit.traillog.core

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportRepositoryTest {
    private val store = InMemoryReportStore()
    private val api = FakeTrailApi(now = { 0 }, latencyMs = 0, seed = emptyList())
    private var syncRequests = 0
    private val repository = ReportRepository(
        store = store,
        syncEngine = SyncEngine(store, api),
        scheduler = { syncRequests++ },
        now = { 500 },
        newId = { "id-1" },
    )

    @Test
    fun `adding a report works offline and asks for a sync`() = runBlocking {
        api.online.value = false

        repository.add("  Heron Loop ", "Fallen tree", Severity.HIGH)

        val saved = repository.reports.first().single()
        assertEquals("Heron Loop", saved.trail)
        assertEquals(500, saved.editedAt)
        assertTrue(saved.pending)
        assertEquals(1, syncRequests)
    }

    @Test
    fun `resolving a synced report marks it pending again`() = runBlocking {
        store.insert(local("a", serverVersion = 1, revision = 1))

        repository.setResolved("a", resolved = true)

        assertTrue(store["a"].resolved)
        assertTrue(store["a"].pending)
        assertEquals(2, store["a"].revision)
        assertEquals(1, syncRequests)
    }

    @Test
    fun `blank reports are rejected before they reach the database`() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.add("Heron Loop", "   ", Severity.LOW) }
        }
        assertTrue(store.all().isEmpty())
        assertEquals(0, syncRequests)
    }
}
