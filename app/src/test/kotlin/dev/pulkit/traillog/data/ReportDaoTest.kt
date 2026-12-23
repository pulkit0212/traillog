package dev.pulkit.traillog.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.pulkit.traillog.core.Severity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Runs the real SQL, because the guards against lost edits live there. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class ReportDaoTest {
    private lateinit var database: TrailLogDatabase
    private lateinit var dao: ReportDao

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TrailLogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.reportDao()
    }

    @After
    fun close() = database.close()

    @Test
    fun `markPushed clears pending when nothing changed since the upload`() = runTest {
        dao.insert(row(revision = 1, pending = true))
        dao.markPushed("a", pushedRevision = 1, serverVersion = 5)

        assertFalse(current().pending)
        assertEquals(5, current().serverVersion)
    }

    @Test
    fun `markPushed keeps pending when the row was edited during the upload`() = runTest {
        dao.insert(row(revision = 1, pending = true))
        dao.setResolved("a", resolved = true, editedAt = 200)
        dao.markPushed("a", pushedRevision = 1, serverVersion = 5)

        assertTrue(current().pending)
        assertTrue(current().resolved)
        assertEquals(5, current().serverVersion)
    }

    @Test
    fun `applyRemote does not overwrite a pending row`() = runTest {
        dao.insert(row(resolved = true, serverVersion = 1, pending = true))
        dao.applyRemote(listOf(row(resolved = false, serverVersion = 9)))

        assertTrue(current().resolved)
    }

    @Test
    fun `applyRemote updates a synced row and ignores older versions`() = runTest {
        dao.insert(row(resolved = false, serverVersion = 1))
        dao.applyRemote(listOf(row(resolved = true, serverVersion = 3)))
        dao.applyRemote(listOf(row(resolved = false, serverVersion = 2)))

        assertTrue(current().resolved)
        assertEquals(3, current().serverVersion)
    }

    private suspend fun current() = dao.observeAll().first().single()

    private fun row(
        resolved: Boolean = false,
        serverVersion: Long = 0,
        revision: Long = 1,
        pending: Boolean = false,
    ) = ReportEntity("a", "Heron Loop", "Fallen tree", Severity.HIGH, resolved, 100, serverVersion, revision, pending)
}
