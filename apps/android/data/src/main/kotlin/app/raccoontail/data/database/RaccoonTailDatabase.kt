package app.raccoontail.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos de la colección. El diagrama y el porqué de cada tabla están en
 * docs/arquitectura.md, sección "Datos de la colección".
 *
 * Al cambiar una tabla hay que subir `version` y escribir una migración: es el paso que
 * adapta los datos que el usuario ya tiene. Sin ella, la app no abriría.
 */
@Database(
    version = 7,
    entities = [
        WatchedFolderEntity::class,
        BookFileEntity::class,
        PreviousAddressEntity::class,
        ReviewItemEntity::class,
        ReviewMatchEntity::class,
        CatalogEntryEntity::class,
        SeriesEntity::class,
        SeriesTitleEntity::class,
        AuthorEntity::class,
        SeriesAuthorEntity::class,
        VolumeEntity::class,
        ReadingProgressEntity::class,
        BookmarkEntity::class
    ],
    // Las escribe Room comparando los esquemas guardados en data/schemas/.
    autoMigrations = [
        // Añade la tabla previous_address.
        AutoMigration(from = 1, to = 2),
        // Añade review_item.needs_check y review_item.proposed_author.
        AutoMigration(from = 2, to = 3),
        // Las tablas no cambian: solo pone en la cola lo que faltaba consultar.
        AutoMigration(from = 3, to = 4, spec = QueueOldProposals::class),
        // Añade series.is_favorite y volume.spine_color.
        AutoMigration(from = 4, to = 5),
        // Añade volume.accent_color.
        AutoMigration(from = 5, to = 6, spec = RecalculateCoverColors::class),
        // Añade volume.status_changed_at.
        AutoMigration(from = 6, to = 7)
    ]
)
@TypeConverters(Converters::class)
abstract class RaccoonTailDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao

    abstract fun watchedFolderDao(): WatchedFolderDao

    abstract fun bookFileDao(): BookFileDao

    abstract fun previousAddressDao(): PreviousAddressDao

    abstract fun reviewDao(): ReviewDao

    abstract fun readingProgressDao(): ReadingProgressDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun catalogDao(): CatalogDao
}

/** Lo que estaba en revisión antes de que hubiera catálogos también se consulta. */
internal class QueueOldProposals : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE review_item SET status = 'PENDING_LOOKUP' WHERE status = 'READY'")
    }
}

/** Los tomos que ya tenían el color del lomo también reciben el segundo color. */
internal class RecalculateCoverColors : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE volume SET spine_color = NULL")
    }
}
