package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import app.raccoontail.domain.ReadingStatus
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** Un tomo y cuándo se leyó por última vez el archivo que se lee de él. */
data class VolumeWithLastRead(
    @Embedded val volume: VolumeEntity,
    @Relation(
        entity = ReadingProgressEntity::class,
        parentColumn = "last_read_file_id",
        entityColumn = "file_id",
        projection = ["updated_at"]
    )
    val lastReadAt: Instant?
)

data class SeriesWithVolumes(
    @Embedded val series: SeriesEntity,
    @Relation(entity = VolumeEntity::class, parentColumn = "id", entityColumn = "series_id")
    val volumes: List<VolumeWithLastRead>
)

/** Consultas de series y tomos. Room escribe el código a partir de cada anotación. */
@Dao
interface SeriesDao {
    @Insert
    suspend fun insert(series: SeriesEntity): Long

    @Insert
    suspend fun insert(volume: VolumeEntity): Long

    /** Avisa otra vez cada vez que cambia una serie, un tomo o su progreso. */
    @Transaction
    @Query("SELECT * FROM series")
    fun observeAll(): Flow<List<SeriesWithVolumes>>

    @Query("SELECT * FROM volume WHERE id = :volumeId")
    suspend fun volume(volumeId: Long): VolumeEntity?

    @Query(
        """
        UPDATE volume SET reading_status = :status, status_set_manually = :manually
        WHERE id = :volumeId
        """
    )
    suspend fun updateStatus(volumeId: Long, status: ReadingStatus, manually: Boolean)

    @Query("UPDATE volume SET last_read_file_id = :fileId WHERE id = :volumeId")
    suspend fun updateLastReadFile(volumeId: Long, fileId: Long)

    /** El tomo que mostraba el progreso de un archivo pasa a mostrar el de otro igual. */
    @Query("UPDATE volume SET last_read_file_id = :toFileId WHERE last_read_file_id = :fromFileId")
    suspend fun replaceLastReadFile(fromFileId: Long, toFileId: Long)
}
