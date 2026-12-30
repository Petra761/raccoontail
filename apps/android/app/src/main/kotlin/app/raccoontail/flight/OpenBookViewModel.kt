package app.raccoontail.flight

import androidx.lifecycle.ViewModel
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.reader.UpcomingBook
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Lo que hace falta saber de un libro para abrirlo o cerrarlo con su portada. */
@HiltViewModel
class OpenBookViewModel @Inject constructor(
    private val series: SeriesRepository,
    private val upcoming: UpcomingBook
) : ViewModel() {
    /** Empieza a leer el archivo, para que esté listo cuando la portada llene la pantalla. */
    fun prepare(bookUri: String) = upcoming.prepare(bookUri)

    /** No se llegó a entrar en el lector. */
    fun forget() = upcoming.forget()

    /** El tomo de [bookUri], o `null` si no está en la biblioteca. */
    suspend fun find(bookUri: String): BookInLibrary? = series.observeBook(bookUri).first()
}
