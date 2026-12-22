package app.raccoontail.reader.di

import app.raccoontail.reader.MediaVoiceControl
import app.raccoontail.reader.VoiceControl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

/** Le dice a Hilt qué usar cuando el lector pide un [VoiceControl]. */
@Module
@InstallIn(ViewModelComponent::class)
internal interface VoiceControlModule {
    @Binds
    fun voiceControl(control: MediaVoiceControl): VoiceControl
}
