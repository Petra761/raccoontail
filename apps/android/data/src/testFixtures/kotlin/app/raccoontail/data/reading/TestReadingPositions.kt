package app.raccoontail.data.reading

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.testDatabase
import java.io.File
import java.util.UUID
import kotlin.time.Clock

/** Almacenamiento vacío como el de la versión 0.1.0, en un archivo temporal. */
fun testLegacyStorage(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.create {
        File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
    }

/** Repositorio de posiciones para pruebas. Sin más datos, empieza vacío. */
fun testReadingPositions(
    context: Context,
    database: RaccoonTailDatabase = testDatabase(context),
    legacyStorage: DataStore<Preferences> = testLegacyStorage(context),
    clock: Clock = Clock.System
): ReadingPositionRepository {
    val files = LooseFiles(context, database, FileFingerprinter(context), clock)
    return ReadingPositionRepository(
        database = database,
        files = files,
        legacyPositions = LegacyPositions(legacyStorage, database, files, clock),
        clock = clock
    )
}

/** Repositorio de marcadores para pruebas. */
fun testBookmarks(
    context: Context,
    database: RaccoonTailDatabase,
    clock: Clock = Clock.System
): BookmarkRepository = BookmarkRepository(
    database,
    LooseFiles(context, database, FileFingerprinter(context), clock),
    clock
)
