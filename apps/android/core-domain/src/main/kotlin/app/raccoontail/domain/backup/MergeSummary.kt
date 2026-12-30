package app.raccoontail.domain.backup

/**
 * Qué cambia al sumar un respaldo, para mostrarlo antes de hacerlo.
 *
 * @property newVolumeCount tomos que se agregan, y [seriesOfNewVolumesCount], de cuántas series.
 * @property updatedVolumeCount tomos que ya estaban y siguen por donde dice el respaldo.
 * @property changesNothing ya estaba todo.
 */
data class MergeSummary(
    val newVolumeCount: Int,
    val seriesOfNewVolumesCount: Int,
    val updatedVolumeCount: Int,
    val newBookmarkCount: Int,
    val changesNothing: Boolean
)

/** Compara la colección de antes con la que salió de [mergeLibraries]. */
fun summarizeMerge(before: Library, merged: Library): MergeSummary {
    val volumesBefore = before.volumes.associateBy { it.localId }
    val newVolumes = merged.volumes.filter { it.localId == null }
    val updated =
        merged.volumes.count { volume ->
            volume.localId != null &&
                volume.progressByFile != volumesBefore[volume.localId]?.progressByFile
        }
    return MergeSummary(
        newVolumeCount = newVolumes.size,
        seriesOfNewVolumesCount =
            merged.series.count { one -> one.volumes.any { it.localId == null } },
        updatedVolumeCount = updated,
        newBookmarkCount = merged.bookmarkCount - before.bookmarkCount,
        changesNothing = merged == before
    )
}

private val LibraryVolume.progressByFile
    get() = files.filter { it.progress != null }.associate { it.fingerprint to it.progress }

private val Library.bookmarkCount
    get() = (volumes.flatMap { it.files } + looseFiles).sumOf { it.bookmarks.size }
