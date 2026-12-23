package app.raccoontail.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Base de datos de la colección. El diagrama y el porqué de cada tabla están en
 * docs/arquitectura.md, sección "Datos de la colección".
 *
 * Al cambiar una tabla hay que subir `version` y escribir una migración: es el paso que
 * adapta los datos que el usuario ya tiene. Sin ella, la app no abriría.
 */
@Database(
    version = 3,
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
        AutoMigration(from = 2, to = 3)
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
}
