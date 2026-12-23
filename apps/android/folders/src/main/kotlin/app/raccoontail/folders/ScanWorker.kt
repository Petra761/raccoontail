package app.raccoontail.folders

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * La revisión de las carpetas como tarea de WorkManager: así termina aunque se salga de la
 * app. La piden las funciones de [FolderScans].
 */
@HiltWorker
internal class ScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val scanner: FolderScanner,
    private val afterScan: AfterScan
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val newBookCount = scanner.scan()
        afterScan.run()
        return Result.success(workDataOf(NEW_BOOK_COUNT to newBookCount))
    }

    companion object {
        /** Con qué nombre devuelve cuántos libros nuevos encontró. */
        const val NEW_BOOK_COUNT = "new_book_count"
    }
}
