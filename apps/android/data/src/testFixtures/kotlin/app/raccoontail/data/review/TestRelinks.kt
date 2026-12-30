package app.raccoontail.data.review

import android.content.Context
import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.book.testBookFinder
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import kotlin.time.Clock

/** El reenlace con las piezas de verdad y la base de datos de la prueba. */
fun testRelinks(context: Context, database: RaccoonTailDatabase): RelinkRepository {
    val fingerprinter = FileFingerprinter(context)
    return RelinkRepository(
        database = database,
        fingerprinter = fingerprinter,
        finder = testBookFinder(context, database),
        reader = BookDetailsReader(BookOpener(context)),
        looseFiles = LooseFiles(context, database, fingerprinter, Clock.System),
        folderFiles = FolderFilesRepository(database, Clock.System),
        sameProgress = SameProgress(BookOpener(context)),
        clock = Clock.System
    )
}
