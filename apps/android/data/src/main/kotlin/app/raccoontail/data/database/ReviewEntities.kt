package app.raccoontail.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.UnreadableReason
import kotlin.time.Instant

/** Respuesta de un catálogo en línea, guardada para usarla sin conexión. */
@Entity(
    tableName = "catalog_entry",
    indices = [Index("source", "external_id", unique = true)]
)
data class CatalogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: CatalogSource,
    @ColumnInfo(name = "external_id") val externalId: String,
    val kind: SeriesKind,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "cover_path") val coverPath: String? = null,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Instant
)

/**
 * Un archivo en la lista de revisión, con lo que la app propone para él. Los que esperan
 * conexión ([ReviewStatus.PENDING_LOOKUP]) forman la cola de consultas al catálogo.
 */
@Entity(
    tableName = "review_item",
    foreignKeys = [
        ForeignKey(
            entity = BookFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["file_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["target_series_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = BookFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["duplicate_of_file_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CatalogEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["chosen_catalog_entry_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("file_id", unique = true),
        Index("status"),
        Index("target_series_id"),
        Index("duplicate_of_file_id"),
        Index("chosen_catalog_entry_id")
    ]
)
data class ReviewItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "file_id") val fileId: Long,
    val status: ReviewStatus,
    @ColumnInfo(name = "unreadable_reason") val unreadableReason: UnreadableReason? = null,
    @ColumnInfo(name = "approved_offline", defaultValue = "0")
    val approvedOffline: Boolean = false,
    @ColumnInfo(name = "proposal_source") val proposalSource: ProposalSource,
    @ColumnInfo(name = "proposed_kind") val proposedKind: SeriesKind? = null,
    @ColumnInfo(name = "proposed_title") val proposedTitle: String? = null,
    @ColumnInfo(name = "proposed_volume_number") val proposedVolumeNumber: Double? = null,
    @ColumnInfo(name = "proposed_author") val proposedAuthor: String? = null,
    @ColumnInfo(name = "needs_check", defaultValue = "0") val needsCheck: Boolean = false,
    @ColumnInfo(name = "proposed_cover_path") val proposedCoverPath: String? = null,
    @ColumnInfo(name = "target_series_id") val targetSeriesId: Long? = null,
    @ColumnInfo(name = "duplicate_of_file_id") val duplicateOfFileId: Long? = null,
    @ColumnInfo(name = "chosen_catalog_entry_id") val chosenCatalogEntryId: Long? = null,
    @ColumnInfo(name = "lookup_attempts", defaultValue = "0") val lookupAttempts: Int = 0,
    @ColumnInfo(name = "last_lookup_at") val lastLookupAt: Instant? = null,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant
)

/** Una de las obras que pueden corresponder a un archivo en revisión. */
@Entity(
    tableName = "review_match",
    foreignKeys = [
        ForeignKey(
            entity = ReviewItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["review_item_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CatalogEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["catalog_entry_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("review_item_id", "catalog_entry_id", unique = true),
        Index("catalog_entry_id")
    ]
)
data class ReviewMatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "review_item_id") val reviewItemId: Long,
    @ColumnInfo(name = "catalog_entry_id") val catalogEntryId: Long,
    val score: Double
)
