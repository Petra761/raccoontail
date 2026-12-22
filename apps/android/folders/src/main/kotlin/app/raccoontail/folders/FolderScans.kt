package app.raccoontail.folders

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.first

private const val SCAN = "folder_scan"
internal const val DAILY_SCAN = "daily_folder_scan"

/** Pide las revisiones de las carpetas. Las hace [ScanWorker] en segundo plano. */
class FolderScans @Inject constructor(@param:ApplicationContext private val context: Context) {
    // Se pide cada vez y no al crear esta clase: WorkManager arranca después que Hilt.
    private val workManager get() = WorkManager.getInstance(context)

    /** Revisa las carpetas y deja programada la revisión diaria. */
    fun onAppOpened() {
        // KEEP: si ya hay una en marcha o en espera, no se pide otra.
        workManager.enqueueUniqueWork(SCAN, ExistingWorkPolicy.KEEP, newRequest())

        val whileCharging = Constraints.Builder().setRequiresCharging(true).build()
        workManager.enqueueUniquePeriodicWork(
            DAILY_SCAN,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ScanWorker>(Duration.ofDays(1))
                .setConstraints(whileCharging)
                .build()
        )
    }

    /** Revisa las carpetas en cuanto acabe la revisión en curso, si la hay. */
    fun scanSoon() = enqueueAfterCurrent(newRequest())

    /**
     * Como [scanSoon], pero espera a que termine. Devuelve cuántos libros nuevos encontró, o
     * `null` si falló.
     */
    suspend fun scanNow(): Int? {
        val request = newRequest()
        enqueueAfterCurrent(request)
        val finished =
            workManager.getWorkInfoByIdFlow(request.id).first { it?.state?.isFinished == true }
        return finished
            ?.takeIf { it.state == WorkInfo.State.SUCCEEDED }
            ?.outputData
            ?.getInt(ScanWorker.NEW_BOOK_COUNT, 0)
    }

    /**
     * Se pone en cola y no se descarta: la revisión en curso quizá ya pasó por la carpeta
     * que se acaba de agregar.
     */
    private fun enqueueAfterCurrent(request: OneTimeWorkRequest) {
        workManager.enqueueUniqueWork(SCAN, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    private fun newRequest() = OneTimeWorkRequestBuilder<ScanWorker>().build()
}
