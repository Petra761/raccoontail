package app.raccoontail.books

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.EmptyScreen

/** Libros: tendrá los estantes y la búsqueda de la colección. */
@Composable
fun BooksScreen(modifier: Modifier = Modifier) {
    EmptyScreen(message = stringResource(R.string.books_empty), modifier = modifier)
}
