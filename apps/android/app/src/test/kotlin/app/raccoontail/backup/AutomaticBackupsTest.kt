package app.raccoontail.backup

import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.raccoontail.data.backup.AutomaticBackup
import app.raccoontail.data.backup.TestBackups
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.domain.SeriesKind
import java.io.File
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AutomaticBackupsTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val file = File(context.filesDir, "auto-backup/raccoontail.zip")

    @Before
    fun startWorkManager() {
        val backups = TestBackups(context, database)
        val automatic = AutomaticBackup(context, backups.repository, backups.archive)
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters
                ): ListenableWorker = AutomaticBackupWorker(appContext, workerParameters, automatic)
            }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration
                .Builder()
                .setMinimumLoggingLevel(Log.WARN)
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(factory)
                .build()
        )
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `al salir de la app queda escrito el respaldo`() = runBlocking {
        val series = database.seriesDao()
        val date = Instant.fromEpochSeconds(1)
        val id =
            series.insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Overlord",
                    createdAt = date
                )
            )
        series.insert(VolumeEntity(seriesId = id, number = 1.0, createdAt = date))

        AutomaticBackups(context).onAppLeft()

        val work =
            WorkManager
                .getInstance(context)
                .getWorkInfosForUniqueWorkFlow(AUTOMATIC_BACKUP)
                .first { all -> all.isNotEmpty() && all.all { it.state.isFinished } }
                .single()
        assertEquals(WorkInfo.State.SUCCEEDED, work.state)
        assertTrue(file.exists())
    }
}
