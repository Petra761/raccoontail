package app.raccoontail.importing.di

import app.raccoontail.folders.AfterScan
import app.raccoontail.importing.BookImporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Conecta la importación con la búsqueda de libros. */
@Module
@InstallIn(SingletonComponent::class)
internal interface ImportingModule {
    @Binds
    fun afterScan(importer: BookImporter): AfterScan
}
