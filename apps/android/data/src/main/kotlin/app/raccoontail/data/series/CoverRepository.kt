package app.raccoontail.data.series

import androidx.room.withTransaction
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.catalog.toSavedWork
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.review.CoverFiles
import javax.inject.Inject
import kotlin.time.Clock

/** La portada que trae uno de los archivos de un tomo. */
data class FileCover(val path: String, val fileName: String, val language: String?)

/**
 * Las portadas entre las que se puede elegir para un tomo.
 *
 * @property current la que lleva puesta.
 * @property catalog la obra de su serie, o `null` si no se ha identificado. Su portada puede
 *   estar sin descargar.
 * @property user la última imagen que eligió el usuario, aunque ahora lleve otra.
 */
data class CoverOptions(
    val volumeId: Long,
    val current: String?,
    val files: List<FileCover>,
    val catalog: SavedWork?,
    val user: String?
)

/** Un cambio de portada, para poder deshacerlo. */
class CoverChange internal constructor(
    internal val volumeId: Long,
    internal val pathBefore: String?,
    internal val sourceBefore: CoverSource?,
    internal val pathAfter: String,
    /** La imagen se guardó con este cambio: al deshacerlo sobra. */
    internal val isNewImage: Boolean
)

/** Cambia la portada de un tomo por otra del archivo, del catálogo o del celular. */
class CoverRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val series = database.seriesDao()

    /** Es `null` si el tomo ya no existe. */
    suspend fun options(volumeId: Long): CoverOptions? {
        val row =
            series.shelf().find { one -> one.volumes.any { it.volume.id == volumeId } }
                ?: return null
        val (volume, files) = row.volumes.first { it.volume.id == volumeId }
        return CoverOptions(
            volumeId = volumeId,
            current = volume.coverPath,
            files =
                files.map { it.file }.mapNotNull { file ->
                    covers.of(file.fingerprint ?: "${file.id}")?.let {
                        FileCover(it, file.fileName, file.language)
                    }
                },
            catalog = row.series.catalogEntryId?.let {
                database.catalogDao().byId(it)
            }?.toSavedWork(),
            // Si el tomo se unió con otro, la suya puede tener el nombre del otro.
            user =
                volume.coverPath.takeIf { volume.coverSource == CoverSource.USER }
                    ?: covers.userImages(volumeId).lastOrNull()
        )
    }

    /** Pone la portada [path]. Devuelve `null` si ya la tenía o si el tomo no existe. */
    suspend fun choose(volumeId: Long, path: String, source: CoverSource): CoverChange? =
        change(volumeId, path, source, isNewImage = false)

    /**
     * Pone una copia de la imagen [imageUri]. Devuelve `null`, sin cambiar nada, si no se puede
     * abrir o si el tomo no existe.
     */
    suspend fun chooseImage(volumeId: Long, imageUri: String): CoverChange? {
        val older = covers.userImages(volumeId)
        val path = covers.saveUserImage(imageUri, volumeId, clock.now()) ?: return null
        val change = change(volumeId, path, CoverSource.USER, isNewImage = true)
        // La última se queda: "Deshacer" puede volver a ella.
        covers.delete(older.dropLast(1).filter { it != change?.pathBefore })
        return change
    }

    /** Vuelve a la portada anterior, salvo que haya cambiado otra vez. */
    suspend fun undo(change: CoverChange) {
        val isUndone =
            database.withTransaction {
                val isSame = series.volume(change.volumeId)?.coverPath == change.pathAfter
                if (isSame) {
                    series.updateCover(change.volumeId, change.pathBefore, change.sourceBefore)
                }
                isSame
            }
        if (isUndone && change.isNewImage) covers.delete(listOf(change.pathAfter))
    }

    private suspend fun change(
        volumeId: Long,
        path: String,
        source: CoverSource,
        isNewImage: Boolean
    ): CoverChange? = database.withTransaction {
        val before = series.volume(volumeId)
        if (before == null || before.coverPath == path) return@withTransaction null
        series.updateCover(volumeId, path, source)
        CoverChange(volumeId, before.coverPath, before.coverSource, path, isNewImage)
    }
}
