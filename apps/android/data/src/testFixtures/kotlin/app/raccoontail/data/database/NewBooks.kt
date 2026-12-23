package app.raccoontail.data.database

import app.raccoontail.data.review.FileToImport
import kotlinx.coroutines.flow.Flow

/** Los libros que encontró la búsqueda y aún no se han importado. */
val RaccoonTailDatabase.newBooks: Flow<List<FileToImport>>
    get() = reviewDao().observeFilesToImport()
