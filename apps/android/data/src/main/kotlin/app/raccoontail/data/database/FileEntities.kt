package app.raccoontail.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.IgnoreReason
import kotlin.time.Instant

// Cada clase es una tabla y cada propiedad, una columna. Qué significa cada una está en
// docs/diagramas/base-de-datos/coleccion.dbml.

/** Carpeta que el usuario eligió para vigilar. */
@Entity(
    tableName = "watched_folder",
    indices = [Index("tree_uri", unique = true)]
)
data class WatchedFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "tree_uri") val treeUri: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "has_access", defaultValue = "1") val hasAccess: Boolean = true,
    @ColumnInfo(name = "added_at") val addedAt: Instant,
    @ColumnInfo(name = "last_scanned_at") val lastScannedAt: Instant? = null
)

/**
 * Archivo de un libro. Los que se abren sueltos, fuera de las carpetas vigiladas, no
 * tienen [folderId].
 *
 * Quitar su carpeta o su tomo no lo borra: solo deja vacía esa columna.
 */
@Entity(
    tableName = "book_file",
    foreignKeys = [
        ForeignKey(
            entity = WatchedFolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = VolumeEntity::class,
            parentColumns = ["id"],
            childColumns = ["volume_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("document_uri", unique = true),
        Index("fingerprint"),
        Index("folder_id"),
        Index("volume_id")
    ]
)
data class BookFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "folder_id") val folderId: Long? = null,
    @ColumnInfo(name = "volume_id") val volumeId: Long? = null,
    @ColumnInfo(name = "document_uri") val documentUri: String,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    val format: BookFormat,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    @ColumnInfo(name = "last_modified_at") val lastModifiedAt: Instant,
    val fingerprint: String? = null,
    @ColumnInfo(defaultValue = "PRESENT") val presence: FilePresence = FilePresence.PRESENT,
    @ColumnInfo(name = "missing_since") val missingSince: Instant? = null,
    @ColumnInfo(name = "ignored_reason") val ignoredReason: IgnoreReason? = null,
    @ColumnInfo(name = "ignored_at") val ignoredAt: Instant? = null,
    val language: String? = null,
    @ColumnInfo(name = "embedded_title") val embeddedTitle: String? = null,
    @ColumnInfo(name = "embedded_author") val embeddedAuthor: String? = null,
    @ColumnInfo(name = "embedded_series") val embeddedSeries: String? = null,
    @ColumnInfo(name = "embedded_volume_number") val embeddedVolumeNumber: Double? = null,
    @ColumnInfo(name = "added_at") val addedAt: Instant
)

/**
 * Otra dirección por la que se conoció un archivo: la que tenía antes de moverse o la que
 * dio "Abrir EPUB". Un lector o una voz que ya estaban abiertos solo conocen esa.
 */
@Entity(
    tableName = "previous_address",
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
data class PreviousAddressEntity(
    @PrimaryKey @ColumnInfo(name = "document_uri") val documentUri: String,
    @ColumnInfo(name = "file_id") val fileId: Long
)
