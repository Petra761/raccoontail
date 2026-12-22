package app.raccoontail.data.database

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
    version = 1,
    entities = [
        WatchedFolderEntity::class,
        BookFileEntity::class,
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
    ]
)
@TypeConverters(Converters::class)
abstract class RaccoonTailDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao

    abstract fun bookFileDao(): BookFileDao

    abstract fun readingProgressDao(): ReadingProgressDao
}
