package app.raccoontail.importing

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Las consultas a los catálogos como tarea de WorkManager: espera a que haya internet y
 * termina aunque se salga de la app. La pide [LookupScheduler].
 */
@HiltWorker
internal class LookupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val lookup: CatalogLookup
) : CoroutineWorker(context, parameters) {
    // retry: WorkManager la repite más tarde, cada vez con más espera.
    override suspend fun doWork(): Result = if (lookup.run()) Result.success() else Result.retry()
}
