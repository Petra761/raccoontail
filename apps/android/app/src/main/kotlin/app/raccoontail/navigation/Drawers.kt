package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import app.raccoontail.backup.BackupStatus
import app.raccoontail.backup.SUITCASE_ID
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.CoverPlaces

/**
 * Los cajones de Ajustes: lo que asoma de cada uno sale y se pone en su pantalla, y al volver
 * regresa a su cajón.
 *
 * @param animates en `false` nada se mueve.
 */
class Drawers(private val backStack: MutableList<NavKey>, private val animates: () -> Boolean) {
    // Lo que asoma de cada cajón. Se numeran por separado: pueden repetirse.
    val folderPlaces = CoverPlaces()
    val ignoredPlaces = CoverPlaces()
    val backupPlaces = CoverPlaces()

    val folders = BooksEntrance()
    val ignored = BooksEntrance()
    val backup = BooksEntrance()

    /** Lo que Ajustes ya sabía, para no esperar a la base de datos. */
    var knownFolders: List<WatchedFolder>? = null
        private set
    var knownIgnored: List<IgnoredFile>? = null
        private set
    var knownBackup: BackupStatus? = null
        private set

    /** @param known las carpetas del cajón. Sin ellas, la pantalla entra como una hoja. */
    fun openFolders(known: List<WatchedFolder>? = null) {
        knownFolders = known
        open(FoldersRoute, folders, folderPlaces, known.orEmpty().map { it.id })
    }

    fun openIgnored(known: List<IgnoredFile>? = null) {
        knownIgnored = known
        open(IgnoredFilesRoute, ignored, ignoredPlaces, known.orEmpty().map { it.fileId })
    }

    fun openBackup(known: BackupStatus?) {
        knownBackup = known
        open(BackupRoute, backup, backupPlaces, listOf(SUITCASE_ID))
    }

    /** Cierra [route], si sigue abierta. */
    fun close(route: NavKey) {
        val toSettings = backStack.getOrNull(backStack.indexOf(route) - 1) == SettingsRoute
        when (route) {
            FoldersRoute -> folders.leave(folderPlaces.takeIf { toSettings }, animates())
            IgnoredFilesRoute -> ignored.leave(ignoredPlaces.takeIf { toSettings }, animates())
            BackupRoute -> backup.leave(backupPlaces.takeIf { toSettings }, animates())
        }
        backStack.close(route)
    }

    private fun open(route: NavKey, entrance: BooksEntrance, places: CoverPlaces, ids: List<Long>) {
        val current = backStack.last()
        if (current == route) return
        entrance.enter(places.takeIf { current == SettingsRoute }, ids, animates())
        backStack.open(route)
    }
}
