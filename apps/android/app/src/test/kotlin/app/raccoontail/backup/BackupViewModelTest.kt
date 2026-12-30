package app.raccoontail.backup

import android.net.Uri
import androidx.work.testing.WorkManagerTestInitHelper
import app.raccoontail.data.backup.TestBackups
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.domain.SeriesKind
import app.raccoontail.folders.FolderScans
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val newDatabase = testDatabase(context)

    @Test
    fun `lo que se guarda en un celular se suma en otro`() = backupTest {
        addSeries()
        val zip = uri("raccoontail.zip")
        val old = viewModel(old = true)
        old.save(zip)
        assertEquals(BackupResult.SAVED, old.result.soon())

        val new = viewModel(old = false)
        new.read(zip)
        val dialog = new.dialog.soon() as BackupDialog.Confirm
        assertEquals(1, dialog.summary.newVolumeCount)
        assertEquals("todavía no", 0, newDatabase.seriesDao().shelf().size)

        new.add(dialog.backup, withSettings = true)

        assertEquals(BackupResult.ADDED, new.result.soon())
        assertNull(new.dialog.value)
        assertEquals(1, newDatabase.seriesDao().shelf().size)
    }

    @Test
    fun `de otro archivo dice cual es y no cambia nada`() = backupTest {
        val uri = uri("vacaciones.zip")
        File(temporary.root, "vacaciones.zip").writeText("fotos")
        val viewModel = viewModel(old = false)

        viewModel.read(uri)

        assertEquals(BackupDialog.NotABackup("vacaciones.zip"), viewModel.dialog.soon())
    }

    private fun uri(name: String) = Uri.fromFile(File(temporary.root, name)).toString()

    private fun viewModel(old: Boolean): BackupViewModel {
        val data = if (old) database else newDatabase
        return BackupViewModel(
            TestBackups(context, data).repository,
            LooseFiles(context, data, FileFingerprinter(context), Clock.System),
            FolderScans(context)
        )
    }

    private suspend fun addSeries() {
        val date = Instant.fromEpochSeconds(1)
        val id =
            database.seriesDao().insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Overlord",
                    createdAt = date
                )
            )
        database.seriesDao().insert(VolumeEntity(seriesId = id, number = 1.0, createdAt = date))
    }

    private suspend fun <T : Any> Flow<T?>.soon(): T =
        withTimeout(10.seconds) { filterNotNull().first() }

    private fun backupTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        // Lo del ViewModel corre en este mismo hilo.
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            test()
        } finally {
            Dispatchers.resetMain()
            database.close()
            newDatabase.close()
        }
    }
}
