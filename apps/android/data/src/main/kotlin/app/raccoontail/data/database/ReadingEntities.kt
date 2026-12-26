package app.raccoontail.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlin.time.Instant

/**
 * Por dónde va cada archivo. La escriben el lector y la voz.
 *
 * @property returnLocatorJson página a la que lleva "Volver a donde estabas", o `null`
 *   si no hay ningún salto que deshacer.
 */
@Entity(
    tableName = "reading_progress",
    foreignKeys = [
        ForeignKey(
            entity = BookFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["file_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReadingProgressEntity(
    @PrimaryKey @ColumnInfo(name = "file_id") val fileId: Long,
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    @ColumnInfo(name = "return_locator_json") val returnLocatorJson: String? = null,
    val progression: Double,
    @ColumnInfo(name = "active_reading_ms", defaultValue = "0") val activeReadingMs: Long = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant
)

@Entity(
    tableName = "bookmark",
    foreignKeys = [
        ForeignKey(
            entity = BookFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["file_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("file_id")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "file_id") val fileId: Long,
    @ColumnInfo(name = "locator_json") val locatorJson: String,
    val label: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Instant
)
