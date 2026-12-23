package dev.pulkit.traillog.ui

import dev.pulkit.traillog.core.FakeTrailApi
import dev.pulkit.traillog.core.RemoteReport
import dev.pulkit.traillog.core.Report
import dev.pulkit.traillog.core.ReportRepository
import dev.pulkit.traillog.core.ReportStore
import dev.pulkit.traillog.core.Severity
import dev.pulkit.traillog.core.SyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModelTest {
    private val api = FakeTrailApi(now = { 0 }, latencyMs = 0, seed = emptyList())
    private val store = RecordingStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `starts loading, then shows local data`() = runTest {
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.loading)

        observe(viewModel)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.loading)
        assertFalse(viewModel.state.value.syncing)
    }

    @Test
    fun `a report added offline appears at once as pending`() = runTest {
        api.online.value = false
        val viewModel = viewModel()
        observe(viewModel)

        viewModel.add("Heron Loop", "Fallen tree", Severity.HIGH)
        advanceUntilIdle()

        assertEquals("Fallen tree", viewModel.state.value.reports.single().note)
        assertEquals(1, viewModel.state.value.pendingCount)
        assertFalse(viewModel.state.value.online)
    }

    @Test
    fun `a failed refresh says the data is safe, and the message clears once shown`() = runTest {
        api.online.value = false
        val viewModel = viewModel()
        observe(viewModel)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(SyncMessage.SAVED_ON_DEVICE, viewModel.state.value.message)

        viewModel.messageShown()
        advanceUntilIdle()
        assertNull(viewModel.state.value.message)
    }

    private fun viewModel() = ReportsViewModel(
        repository = ReportRepository(
            store = store,
            syncEngine = SyncEngine(store, api),
            scheduler = {},
            now = { 100 },
            newId = { "id-1" },
        ),
        demoServer = api,
    )

    /** WhileSubscribed only runs upstream while something collects. */
    private fun TestScope.observe(viewModel: ReportsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
    }

    /** Just enough storage for ViewModel tests. Sync rules are covered in :core. */
    private class RecordingStore : ReportStore {
        private val rows = MutableStateFlow(emptyList<Report>())
        override fun observeAll() = rows
        override suspend fun pending() = rows.value.filter { it.pending }
        override suspend fun insert(report: Report) { rows.value += report }
        override suspend fun setResolved(id: String, resolved: Boolean, editedAt: Long) = Unit
        override suspend fun markPushed(id: String, pushedRevision: Long, serverVersion: Long) = Unit
        override suspend fun discardLocalEdit(remote: RemoteReport, ifRevision: Long) = Unit
        override suspend fun applyRemote(remote: List<RemoteReport>) = Unit
    }
}
