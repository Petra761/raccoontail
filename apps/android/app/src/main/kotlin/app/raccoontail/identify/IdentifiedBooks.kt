package app.raccoontail.identify

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.raccoontail.design.ShelfBoard
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.coverPlace
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.bookEdge
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.ClothCover

// Los libros que se corrigen. Llegan volando desde la pantalla de antes, y de aquí salen a la
// siguiente. Son dibujos: TalkBack lee el nombre del archivo.

/** Ancho de una portada en la repisa grande de los formularios. */
internal val StageCoverWidth = 118.dp

/** Lo que asoma en ella cada libro por detrás del siguiente. */
internal val StageStep = 14.dp

/** Cuántas portadas caben en esa repisa. */
internal const val MOST_ON_STAGE = 3

private val StageHeight = 180.dp

/** El sitio de la portada de una obra del catálogo. En negativo: no coincide con ningún libro. */
fun workPlace(entryId: Long): Long = -entryId

/**
 * Los libros, cada uno asomando [step] por detrás del siguiente.
 *
 * @param title va en la tapa de los que no tienen portada.
 */
@Composable
internal fun BookStack(covers: List<SubjectCover>, title: String, coverWidth: Dp, step: Dp) {
    Box(Modifier.clearAndSetSemantics {}) {
        covers.forEachIndexed { index, cover ->
            val place =
                Modifier
                    .padding(start = step * index)
                    .fliesFromBefore(cover.id, index)
                    .coverPlace(cover.id)
                    .width(coverWidth)
            if (cover.path == null) {
                ClothCover(title, place)
            } else {
                BookCover(cover.path, place.bookEdge(), title)
            }
        }
    }
}

/** La repisa de lado a lado de los formularios, con lo que haya de pie en ella. */
@Composable
internal fun Stage(modifier: Modifier = Modifier, books: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxWidth()) {
        Column {
            Spacer(Modifier.height(StageHeight))
            ShelfBoard(Modifier.appearsAfterBooks(), isThick = true)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = books
        )
    }
}

/** El sitio de una portada en [Stage]. Todas apoyan en la repisa, sean del ancho que sean. */
@Composable
internal fun StagePlace(modifier: Modifier = Modifier, cover: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxWidth().height(StageHeight),
        contentAlignment = Alignment.BottomCenter
    ) {
        cover()
    }
}
