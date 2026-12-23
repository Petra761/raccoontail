package app.raccoontail.data.folders

import androidx.room.withTransaction
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.PreviousAddressEntity
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.domain.BookFormat
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Archivo que la revisión encontró en una carpeta, tal como lo describe Android.
 *
 * @property relativePath ruta dentro de la carpeta, con el nombre del archivo.
 */
data class FoundFile(
    val uri: String,
    val name: String,
    val relativePath: String,
    val sizeBytes: Long,
    val modifiedAt: Instant
)

/**
 * Compara los archivos encontrados con los guardados y decide si cada uno es nuevo, si
 * cambió o si es uno conocido que se mudó. Las reglas están en docs/arquitectura.md,
 * sección "Qué pasa en cada revisión".
 *
 * En cada revisión, [markMissing] va antes que [save]: así, un archivo movido encuentra
 * libre su registro anterior.
 */
class FolderFilesRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val clock: Clock
) {
    private val dao = database.bookFileDao()

    /** Marca como no encontrados los archivos de la carpeta que no están en [foundUris]. */
    suspend fun markMissing(folderId: Long, foundUris: Set<String>) {
        database.withTransaction {
            val gone = dao.presentIn(folderId).filter { it.documentUri !in foundUris }
            dao.markMissing(gone.map { it.id }, clock.now())
        }
    }

    /**
     * Si [file] ya se conocía y no cambió, confirma que está en su sitio y devuelve
     * `true`. Con `false` hay que calcular su huella y llamar a [save].
     */
    suspend fun confirmUnchanged(folderId: Long, file: FoundFile): Boolean =
        database.withTransaction {
            val known = dao.atUri(file.uri)
            val unchanged =
                known?.fingerprint != null &&
                    known.sizeBytes == file.sizeBytes &&
                    known.lastModifiedAt == file.modifiedAt
            if (unchanged && !wasRemoved(folderId)) {
                updateIfChanged(known, known.locatedAt(folderId, file))
            }
            unchanged
        }

    /** Guarda un archivo nuevo, cambiado o movido. Devuelve `true` si es un libro nuevo. */
    suspend fun save(folderId: Long, file: FoundFile, fingerprint: String): Boolean =
        database.withTransaction {
            if (wasRemoved(folderId)) return@withTransaction false
            val known = dao.atUri(file.uri)
            // Mismo sitio, otro contenido: se trata como el mismo libro.
            val moved = if (known == null) dao.displacedWith(fingerprint) else null
            val saved = known ?: moved
            if (saved == null) {
                dao.insert(newRow(folderId, file, fingerprint))
            } else {
                val located = saved.locatedAt(folderId, file).copy(fingerprint = fingerprint)
                dao.move(located, newUri = file.uri)
                if (saved.hasOtherContent(fingerprint)) reviewAgain(saved)
            }
            // Uno suelto no estaba en la lista de libros de las carpetas.
            saved == null || (moved != null && moved.isLoose)
        }

    private fun BookFileEntity.hasOtherContent(newFingerprint: String) =
        fingerprint != null && fingerprint != newFingerprint

    /**
     * Lo que se sabía de un libro sin aprobar era de su contenido anterior: quizá estaba a
     * medio copiar. Se importa otra vez, también si estaba ignorado.
     */
    private suspend fun reviewAgain(file: BookFileEntity) {
        if (file.volumeId != null) return
        database.reviewDao().delete(file.id)
        dao.updateIgnored(file.id, reason = null, at = null)
    }

    /** Direcciones de los archivos sueltos a los que falta calcular la huella. */
    suspend fun looseWithoutFingerprint(): List<String> = dao.looseWithoutFingerprint()

    suspend fun saveFingerprint(uri: String, fingerprint: String) =
        dao.updateFingerprint(uri, fingerprint)

    /**
     * Une cada archivo suelto o no encontrado con su copia idéntica de una carpeta, si la
     * hay. Queda un solo registro, con el progreso más reciente y todos los marcadores. Si el
     * otro progreso iba más adelante, queda como página a la que volver.
     */
    suspend fun joinTwins() {
        database.withTransaction {
            for (displaced in dao.displaced()) {
                val fingerprint = displaced.fingerprint ?: continue
                val inFolder = dao.presentWith(fingerprint) ?: continue
                join(displaced, inFolder)
            }
        }
    }

    private suspend fun join(displaced: BookFileEntity, inFolder: BookFileEntity) {
        val bothApproved = displaced.volumeId != null && inFolder.volumeId != null
        if (bothApproved && displaced.volumeId != inFolder.volumeId) return

        // Se conserva el registro con más historia: el del tomo aprobado o, sin tomos,
        // el del libro que la app conocía desde antes en sus carpetas.
        val keepInFolder =
            inFolder.volumeId != null || (displaced.volumeId == null && displaced.isLoose)
        val kept = if (keepInFolder) inFolder else displaced
        val dropped = if (keepInFolder) displaced else inFolder

        keepLatestProgress(kept, dropped)
        database.bookmarkDao().moveAll(fromFileId = dropped.id, toFileId = kept.id)
        database.seriesDao().replaceLastReadFile(fromFileId = dropped.id, toFileId = kept.id)
        database.previousAddressDao().moveAll(fromFileId = dropped.id, toFileId = kept.id)
        // Primero se borra: dos registros no pueden tener la misma dirección.
        dao.delete(dropped.id)
        dao.update(
            kept.copy(
                folderId = inFolder.folderId,
                documentUri = inFolder.documentUri,
                relativePath = inFolder.relativePath,
                fileName = inFolder.fileName,
                sizeBytes = inFolder.sizeBytes,
                lastModifiedAt = inFolder.lastModifiedAt,
                presence = FilePresence.PRESENT,
                missingSince = null,
                embeddedTitle = kept.embeddedTitle ?: dropped.embeddedTitle
            )
        )
        // Un lector ya abierto quizá solo conoce esta.
        dao.savePreviousAddress(PreviousAddressEntity(displaced.documentUri, kept.id))
    }

    private suspend fun keepLatestProgress(kept: BookFileEntity, dropped: BookFileEntity) {
        val progressDao = database.readingProgressDao()
        val current = progressDao.byFile(kept.id)
        val other = progressDao.byFile(dropped.id) ?: return
        if (current == null) {
            progressDao.save(other.copy(fileId = kept.id))
            return
        }
        val (latest, oldest) =
            if (other.updatedAt > current.updatedAt) other to current else current to other
        val furtherPage = oldest.locatorJson.takeIf { oldest.progression > latest.progression }
        progressDao.save(
            latest.copy(
                fileId = kept.id,
                returnLocatorJson = latest.returnLocatorJson ?: furtherPage
            )
        )
    }

    /** El usuario puede quitar una carpeta mientras se revisa. */
    private suspend fun wasRemoved(folderId: Long) = !database.watchedFolderDao().exists(folderId)

    /** Evita avisar a las pantallas cuando la revisión no encontró ningún cambio. */
    private suspend fun updateIfChanged(old: BookFileEntity, new: BookFileEntity) {
        if (new != old) dao.update(new)
    }

    /** El mismo registro, ahora en el sitio donde se encontró [file]. */
    private fun BookFileEntity.locatedAt(folderId: Long, file: FoundFile) = copy(
        folderId = folderId,
        relativePath = file.relativePath,
        fileName = file.name,
        sizeBytes = file.sizeBytes,
        lastModifiedAt = file.modifiedAt,
        presence = FilePresence.PRESENT,
        missingSince = null
    )

    private fun newRow(folderId: Long, file: FoundFile, fingerprint: String) = BookFileEntity(
        folderId = folderId,
        documentUri = file.uri,
        relativePath = file.relativePath,
        fileName = file.name,
        // Es el único formato que busca la revisión por ahora.
        format = BookFormat.EPUB,
        sizeBytes = file.sizeBytes,
        lastModifiedAt = file.modifiedAt,
        fingerprint = fingerprint,
        addedAt = clock.now()
    )

    /** Se abrió con "Abrir EPUB". Los de una carpeta quitada son no encontrados. */
    private val BookFileEntity.isLoose: Boolean
        get() = folderId == null && presence == FilePresence.PRESENT
}
