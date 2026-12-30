package app.raccoontail.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import kotlin.time.Instant

/** Una obra en un formato. Al borrarla se borran sus tomos y sus títulos. */
@Entity(
    tableName = "series",
    foreignKeys = [
        ForeignKey(
            entity = CatalogEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["catalog_entry_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("catalog_entry_id")]
)
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: SeriesKind,
    @ColumnInfo(name = "primary_title") val primaryTitle: String,
    @ColumnInfo(name = "catalog_entry_id") val catalogEntryId: Long? = null,
    @ColumnInfo(name = "is_favorite", defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Instant
)

/** Uno de los títulos conocidos de una serie. La búsqueda usa todos. */
@Entity(
    tableName = "series_title",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["series_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("title"), Index("series_id")]
)
data class SeriesTitleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "series_id") val seriesId: Long,
    val title: String,
    @ColumnInfo(name = "title_type") val titleType: TitleType,
    val language: String? = null
)

@Entity(tableName = "author", indices = [Index("name", unique = true)])
data class AuthorEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** Qué autores tiene cada serie. */
@Entity(
    tableName = "series_author",
    primaryKeys = ["series_id", "author_id"],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["series_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AuthorEntity::class,
            parentColumns = ["id"],
            childColumns = ["author_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("author_id")]
)
data class SeriesAuthorEntity(
    @ColumnInfo(name = "series_id") val seriesId: Long,
    @ColumnInfo(name = "author_id") val authorId: Long
)

/**
 * Un tomo de una serie. Puede tener varios archivos: idiomas o formatos distintos.
 *
 * [spineColor] y [accentColor] salen de la portada y se calculan juntos: quien cambie
 * [coverPath] tiene que dejar [spineColor] en `null`, que significa "sin calcular".
 *
 * [statusChangedAt] es `null` en los tomos que cambiaron de estado antes de que se guardara
 * la fecha, y en los que nunca cambiaron.
 */
@Entity(
    tableName = "volume",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["series_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["last_read_file_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("series_id", "number"), Index("last_read_file_id")]
)
data class VolumeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "series_id") val seriesId: Long,
    val number: Double? = null,
    val title: String? = null,
    @ColumnInfo(name = "cover_path") val coverPath: String? = null,
    @ColumnInfo(name = "cover_source") val coverSource: CoverSource? = null,
    @ColumnInfo(name = "spine_color") val spineColor: Int? = null,
    @ColumnInfo(name = "accent_color") val accentColor: Int? = null,
    @ColumnInfo(name = "reading_status", defaultValue = "PENDING")
    val readingStatus: ReadingStatus = ReadingStatus.PENDING,
    @ColumnInfo(name = "status_set_manually", defaultValue = "0")
    val statusSetManually: Boolean = false,
    @ColumnInfo(name = "status_changed_at") val statusChangedAt: Instant? = null,
    @ColumnInfo(name = "last_read_file_id") val lastReadFileId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Instant
)
