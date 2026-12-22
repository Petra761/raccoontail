package app.raccoontail

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** La app completa. Desde aquí Hilt crea y reparte las piezas que se comparten. */
@HiltAndroidApp
class RaccoonTailApplication : Application()
