package app.raccoontail.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.raccoontail.data.backup.AutomaticBackup
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Duration
import javax.inject.Inject

internal const val AUTOMATIC_BACKUP = "automatic_backup"
internal const val DAILY_BACKUP = "daily_automatic_backup"

/** Pide que se escriba el respaldo que copia Android. Lo hace [AutomaticBackupWorker]. */
class AutomaticBackups @Inject constructor(@param:ApplicationContext private val context: Context) {
    fun onAppLeft() {
        val workManager = WorkManager.getInstance(context)
        // En cola detrás del que esté en marcha: aquel quizá ya leyó la biblioteca.
        workManager.enqueueUniqueWork(
            AUTOMATIC_BACKUP,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<AutomaticBackupWorker>().build()
        )
        // También una vez al día: con la voz se avanza sin abrir la app.
        workManager.enqueueUniquePeriodicWork(
            DAILY_BACKUP,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AutomaticBackupWorker>(Duration.ofDays(1)).build()
        )
    }
}

/** Escribe el respaldo como tarea de WorkManager: así termina aunque la app se cierre. */
@HiltWorker
internal class AutomaticBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val backup: AutomaticBackup
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        backup.write()
        Result.success()
    } catch (_: IOException) {
        // Sin espacio, por ejemplo. Queda el anterior y se intenta al volver a salir de la app.
        Result.failure()
    }
}
