package app.raccoontail.edit

import app.raccoontail.data.review.BookCorrection
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.isValidVolume
import java.util.Locale

/**
 * Lo que hay escrito en "Completar datos".
 *
 * @property volume vacío si el libro no tiene número de tomo.
 */
data class BookForm(
    val title: String,
    val kind: SeriesKind,
    val author: String,
    val volume: String
) {
    val hasTitle: Boolean get() = title.isNotBlank()

    val canSave: Boolean get() = hasTitle && isValidVolume(volume)

    val correction: BookCorrection
        get() = BookCorrection(title.trim(), kind, author.trim().ifEmpty { null })
}

/** El formulario para corregir [books], con lo que ya se sabe del primero. */
fun bookForm(books: List<PendingBook>, locale: Locale): BookForm {
    val book = books.first()
    return BookForm(
        title = book.title,
        kind = book.kind,
        author = book.author.orEmpty(),
        volume = book.volumeNumber?.let { formatVolume(it, locale) }.orEmpty()
    )
}
