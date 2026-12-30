package app.raccoontail.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import app.raccoontail.data.backup.BackupStorage
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.reading.LegacyReadingStorage
import app.raccoontail.data.reading.ReaderSettingsStorage
import app.raccoontail.data.series.RecentSearchesStorage
import app.raccoontail.data.series.ShelfSettingsStorage
import app.raccoontail.data.voice.VoiceSettingsStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.TimeSource

/** Le dice a Hilt cómo crear lo que no puede crear solo. */
@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    /** Singleton: toda la app comparte una sola base de datos abierta. */
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): RaccoonTailDatabase =
        Room.databaseBuilder(context, RaccoonTailDatabase::class.java, "collection.db").build()

    @Provides
    @LegacyReadingStorage
    fun legacyReadingStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.legacyReadingDataStore

    @Provides
    @VoiceSettingsStorage
    fun voiceSettingsStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.voiceDataStore

    @Provides
    @ReaderSettingsStorage
    fun readerSettingsStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.readerDataStore

    @Provides
    @ShelfSettingsStorage
    fun shelfSettingsStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.shelfDataStore

    @Provides
    @RecentSearchesStorage
    fun recentSearchesStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.searchesDataStore

    @Provides
    @BackupStorage
    fun backupStorage(@ApplicationContext context: Context): DataStore<Preferences> =
        context.backupDataStore

    @Provides
    fun clock(): Clock = Clock.System

    /** Cronómetro: no se altera si cambia la hora del celular. */
    @Provides
    fun timeSource(): TimeSource = TimeSource.Monotonic
}

// Fuera del módulo porque solo puede existir un DataStore por archivo.
private val Context.legacyReadingDataStore by preferencesDataStore(name = "reading")
private val Context.voiceDataStore by preferencesDataStore(name = "voice")
private val Context.readerDataStore by preferencesDataStore(name = "reader")
private val Context.shelfDataStore by preferencesDataStore(name = "shelf")
private val Context.searchesDataStore by preferencesDataStore(name = "searches")
private val Context.backupDataStore by preferencesDataStore(name = "backup")
