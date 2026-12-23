package app.raccoontail.importing

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal const val LOOKUP = "catalog_lookup"

/** Pide las consultas a los catálogos. Las hace [LookupWorker] cuando hay internet. */
class LookupScheduler @Inject constructor(@param:ApplicationContext private val context: Context) {
    // Se pide cada vez y no al crear esta clase: WorkManager arranca después que Hilt.
    private val workManager get() = WorkManager.getInstance(context)

    /** Si se está consultando ahora mismo. */
    val isRunning: Flow<Boolean> =
        flow { emitAll(workManager.getWorkInfosForUniqueWorkFlow(LOOKUP)) }
            .map { works -> works.any { it.state == WorkInfo.State.RUNNING } }
            .distinctUntilChanged()

    /** Consulta lo que haya en la cola en cuanto haya internet. */
    suspend fun lookUpSoon() {
        val whenConnected =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request =
            OneTimeWorkRequestBuilder<LookupWorker>()
                .setConstraints(whenConnected)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, Duration.ofSeconds(30))
                .build()
        // La que está en marcha ya verá lo nuevo. Una que espera por un fallo anterior se
        // cambia por otra que empieza ya.
        val policy =
            if (isRunning.first()) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(LOOKUP, policy, request)
    }
}
