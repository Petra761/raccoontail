package app.raccoontail.folders

import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.WatchedFolderRepository
import kotlin.time.Clock
import kotlin.time.Instant

/** Revisión de carpetas con las piezas de verdad y la base de datos de la prueba. */
internal fun testScanner(context: Context, database: RaccoonTailDatabase) = FolderScanner(
    WatchedFolderRepository(database, Clock.System),
    FolderFilesRepository(database, Clock.System),
    FolderReader(context),
    FileFingerprinter(context)
)

/** Prepara WorkManager para que cree las tareas con [scanner], como hace Hilt en la app. */
internal fun startTestWorkManager(
    context: Context,
    scanner: FolderScanner,
    afterScan: AfterScan = AfterScan {}
) {
    val factory =
        object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = ScanWorker(appContext, workerParameters, scanner, afterScan)
        }
    WorkManagerTestInitHelper.initializeTestWorkManager(
        context,
        Configuration
            .Builder()
            .setWorkerFactory(factory)
            .setMinimumLoggingLevel(Log.ERROR)
            .build()
    )
}

/** Progreso de lectura cualquiera, para comprobar que no se pierde. */
internal fun progress(fileId: Long) = ReadingProgressEntity(
    fileId = fileId,
    locatorJson = "{}",
    progression = 0.5,
    updatedAt = Instant.fromEpochSeconds(5)
)
