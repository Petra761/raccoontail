package app.raccoontail.domain

import kotlin.time.Instant

/**
 * Una serie que ya está en el estante. Es una obra en un formato: la light novel y el manga
 * de una misma obra son dos series.
 *
 * @property title título en japonés romanizado, o el original si no es japonesa.
 * @property otherTitles los demás títulos por los que se la conoce.
 * @property volumes en orden de lectura: por número, y al final los que no tienen.
 * @property secondTitle otro nombre de la serie, para reconocerla.
 * @property catalogEntryId la obra del catálogo que es, o `null` si no se ha identificado.
 * @property catalogSource el catálogo de esa obra.
 */
data class ShelfSeries(
    val id: Long,
    val title: String,
    val otherTitles: List<String>,
    val volumes: List<ShelfVolume>,
    val kind: SeriesKind,
    val secondTitle: String? = null,
    val catalogEntryId: Long? = null,
    val catalogSource: CatalogSource? = null,
    val authors: List<String> = emptyList(),
    val isFavorite: Boolean = false
) {
    /**
     * Es un libro que no pertenece a ninguna serie: por dentro, una serie con un solo
     * tomo sin número. Con número es una serie de la que solo se tiene ese tomo.
     */
    val isStandalone: Boolean
        get() = volumes.size == 1 && volumes.single().number == null

    /** Pendiente si no se empezó ningún tomo, terminada si se terminaron todos. */
    val status: ReadingStatus
        get() = when {
            volumes.all { it.status == ReadingStatus.PENDING } -> ReadingStatus.PENDING
            volumes.all { it.status == ReadingStatus.FINISHED } -> ReadingStatus.FINISHED
            else -> ReadingStatus.READING
        }

    val finishedCount: Int get() = volumes.count { it.status == ReadingStatus.FINISHED }

    /** Lo más reciente entre leer un tomo y agregarlo al estante. */
    val lastActivityAt: Instant?
        get() = volumes.flatMap { listOfNotNull(it.lastReadAt, it.addedAt) }.maxOrNull()

    /** El tomo en lectura. Si hay varios, el que se leyó más recientemente. */
    val readingVolume: ShelfVolume?
        get() = volumes
            .filter { it.status == ReadingStatus.READING }
            .maxWithOrNull(compareBy(nullsFirst()) { it.lastReadAt })

    /**
     * El que sigue: después del que se lee o, si no se lee ninguno, después del terminado de
     * número más alto. Es `null` si la serie no se ha empezado o no hay más tomos.
     */
    val upNext: ShelfVolume?
        get() {
            val last =
                readingVolume
                    ?: volumes.lastOrNull {
                        it.status == ReadingStatus.FINISHED && it.number != null
                    }
            return last?.let(::volumeAfter)
        }

    /** El tomo por el que se va. En una serie terminada, el último. */
    val currentVolume: ShelfVolume
        get() = readingVolume
            ?: upNext
            ?: volumes.firstOrNull { it.status != ReadingStatus.FINISHED }
            ?: volumes.last()

    /** El tomo que se lee después de [volume], o `null` si el usuario no lo tiene. */
    fun volumeAfter(volume: ShelfVolume): ShelfVolume? {
        val number = volume.number ?: return null
        return volumes.firstOrNull { it.number != null && it.number > number }
    }
}

/**
 * Un tomo del estante. Puede tener varios archivos: idiomas o formatos distintos.
 *
 * @property number admite tomos como 1.5. Es `null` si no se conoce o si el libro no
 *   pertenece a ninguna serie.
 * @property lastReadFileId el último archivo que se leyó de él.
 * @property addedAt cuándo entró en el estante.
 * @property spineColor color del lomo (0xRRGGBB), o `null` si aún no se ha calculado.
 * @property accentColor segundo color de la portada, o `null` si no tiene.
 */
data class ShelfVolume(
    val id: Long,
    val number: Double?,
    val files: List<ShelfFile>,
    val coverPath: String? = null,
    val status: ReadingStatus = ReadingStatus.PENDING,
    val lastReadFileId: Long? = null,
    val addedAt: Instant? = null,
    val spineColor: Int? = null,
    val accentColor: Int? = null
) {
    /** El último archivo que se leyó. Su progreso es el del tomo. */
    val currentFile: ShelfFile? get() = files.find { it.fileId == lastReadFileId }

    val progression: Double? get() = currentFile?.progression

    val lastReadAt: Instant? get() = currentFile?.lastReadAt

    /** Los archivos que se pueden abrir. */
    val availableFiles: List<ShelfFile> get() = files.filter { !it.isMissing }

    /** Qué hacer al tocarlo. */
    fun toOpen(): VolumeToOpen {
        val available = availableFiles
        val known = available.find { it.fileId == lastReadFileId } ?: available.singleOrNull()
        return when {
            known != null -> VolumeToOpen.Open(known)

            available.isEmpty() -> VolumeToOpen.Missing(files)

            else ->
                VolumeToOpen.Choose(
                    files = available,
                    suggested =
                        available.find { sameLanguage(it.language, "es") } ?: available.first()
                )
        }
    }
}

/**
 * Uno de los archivos de un tomo.
 *
 * @property isMissing ya no está en su carpeta, pero conserva su progreso.
 * @property progression parte leída, de 0 a 1, o `null` si nunca se abrió.
 */
data class ShelfFile(
    val fileId: Long,
    val uri: String,
    val fileName: String,
    val language: String?,
    val isMissing: Boolean,
    val progression: Double?,
    val lastReadAt: Instant?,
    val bookmarkCount: Int
)

/** Qué pasa al tocar un tomo. */
sealed interface VolumeToOpen {
    data class Open(val file: ShelfFile) : VolumeToOpen

    /** Tiene varios archivos y no se ha leído ninguno: elige el usuario. */
    data class Choose(val files: List<ShelfFile>, val suggested: ShelfFile) : VolumeToOpen

    /** Ninguno de sus archivos está en su carpeta. */
    data class Missing(val files: List<ShelfFile>) : VolumeToOpen
}
