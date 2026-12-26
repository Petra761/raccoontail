package app.raccoontail.di

import android.content.ComponentName
import android.content.Context
import app.raccoontail.data.voice.VoiceServiceComponent
import app.raccoontail.voice.VoiceService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** Le dice al lector cuál es el servicio de voz, sin que tenga que conocer ese módulo. */
@Module
@InstallIn(SingletonComponent::class)
object VoiceServiceModule {
    @Provides
    @VoiceServiceComponent
    fun voiceService(@ApplicationContext context: Context): ComponentName =
        ComponentName(context, VoiceService::class.java)
}
