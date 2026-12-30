package app.raccoontail.data.backup

import android.content.Context
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.reading.ReaderSettingsRepository
import app.raccoontail.data.reading.testLegacyStorage
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.series.ShelfSettingsRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
import kotlin.time.Clock

/** Los respaldos de una app de prueba, con sus propios ajustes. */
class TestBackups(context: Context, database: RaccoonTailDatabase, clock: Clock = Clock.System) {
    private val covers = CoverFiles(context)
    val reader = ReaderSettingsRepository(testLegacyStorage(context))
    val voice = VoiceSettingsRepository(testLegacyStorage(context))
    val shelf = ShelfSettingsRepository(testLegacyStorage(context))
    val archive = BackupArchive(context)
    val library =
        LibraryStore(database, CatalogRepository(database, covers, clock), covers, clock)
    val repository =
        BackupRepository(
            context = context,
            database = database,
            library = library,
            settings = BackupSettingsStore(reader, voice, shelf),
            archive = archive,
            clock = clock,
            dataStore = testLegacyStorage(context)
        )
}
