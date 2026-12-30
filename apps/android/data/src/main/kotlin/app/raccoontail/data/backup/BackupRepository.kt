package app.raccoontail.data.backup

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.room.withTransaction
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.MergeSummary
import app.raccoontail.domain.backup.mergeLibraries
import app.raccoontail.domain.backup.summarizeMerge
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Qualifier
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Cuándo se hizo un respaldo y qué llevaba. */
data class LastBackup(val at: Instant, val volumeCount: Int, val seriesCount: Int)

/** Hace respaldos de la colección y suma los que elige el usuario. */
class BackupRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: RaccoonTailDatabase,
    private val library: LibraryStore,
    private val settings: BackupSettingsStore,
    private val archive: BackupArchive,
    private val clock: Clock,
    @param:BackupStorage private val dataStore: DataStore<Preferences>
) {
    /** El último que se guardó en un archivo. No cuenta la copia que hace Android. */
    val lastBackup: Flow<LastBackup?> =
        dataStore.data.map { saved ->
            val at = saved[LAST_BACKUP_AT] ?: return@map null
            LastBackup(
                at = Instant.fromEpochMilliseconds(at),
                volumeCount = saved[LAST_VOLUME_COUNT] ?: 0,
                seriesCount = saved[LAST_SERIES_COUNT] ?: 0
            )
        }

    /** Lo que iría ahora en un respaldo. */
    suspend fun current() = Backup(
        createdAt = clock.now(),
        library = library.read(),
        settings = settings.read()
    )

    /** Guarda un respaldo en [uri], el archivo que eligió el usuario. `false` si no se pudo. */
    suspend fun saveTo(uri: String): Boolean {
        val backup = current()
        try {
            withContext(Dispatchers.IO) {
                // "wt": si el archivo ya existía y era más largo, no quedan restos al final.
                val output =
                    context.contentResolver.openOutputStream(uri.toUri(), "wt")
                        ?: throw IOException("No se puede escribir en el archivo elegido")
                output.use { archive.write(backup, it) }
            }
        } catch (_: IOException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        dataStore.edit { saved ->
            saved[LAST_BACKUP_AT] = backup.createdAt.toEpochMilliseconds()
            saved[LAST_VOLUME_COUNT] = backup.library.volumes.size
            saved[LAST_SERIES_COUNT] = backup.library.series.size
        }
        return true
    }

    suspend fun read(uri: String): BackupReadResult =
        archive.read { context.contentResolver.openInputStream(uri.toUri()) }

    /** Qué cambiaría al sumar [backup]. No guarda nada. */
    suspend fun summarize(backup: Backup): MergeSummary {
        val local = library.read()
        return withContext(Dispatchers.Default) {
            summarizeMerge(local, mergeLibraries(local, backup.library, clock.now()))
        }
    }

    /** Suma [backup] a la biblioteca. Si algo falla, queda como estaba. */
    suspend fun add(backup: Backup, withSettings: Boolean) {
        // Una sola operación: entre leer y guardar pudo avanzar la lectura.
        database.withTransaction {
            val local = library.read()
            library.save(mergeLibraries(local, backup.library, clock.now()), local)
        }
        if (withSettings) settings.apply(backup.settings)
    }

    private companion object {
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_VOLUME_COUNT = intPreferencesKey("last_volume_count")
        val LAST_SERIES_COUNT = intPreferencesKey("last_series_count")
    }
}

/** Marca el almacenamiento de cuándo se hizo el último respaldo. */
@Qualifier
annotation class BackupStorage
