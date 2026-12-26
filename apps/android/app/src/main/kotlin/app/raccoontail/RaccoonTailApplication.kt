package app.raccoontail

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * La app completa. Desde aquí Hilt crea y reparte las piezas que se comparten, también a las
 * tareas en segundo plano de WorkManager.
 */
@HiltAndroidApp
class RaccoonTailApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
