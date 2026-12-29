package app.raccoontail.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.obi
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PAPER_SPINE
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.flight.coverPlace
import app.raccoontail.shelf.bookEdge
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.COVER_RATIO

// Los libros que asoman de cada caja. Son dibujos: TalkBack lee la etiqueta.

/** Con más, no se distinguirían. */
internal const val MOST_BOOKS = 10

private val BookWidth = 96.dp
private val BookHeight = BookWidth / COVER_RATIO

/** Lo que asoma cada libro por detrás del siguiente, si caben. */
private val MostStep = 31.dp

private val Cloth = Color(0xFF5D6478)
private val LockedBand = Color(0xFFA3262A)

/** Los libros nuevos de una serie, uno detrás de otro. */
@Composable
internal fun BoxScope.GroupBooks(group: ReviewEntry.SeriesGroup, box: ReviewBox?) {
    Overlapped(group.books.take(MOST_BOOKS)) { index, book, position ->
        Box(
            position
                .movesWith(box, BoxedBook(book.fileId, index))
                .coverPlace(book.fileId)
        ) {
            PendingCover(book, Modifier.fillMaxWidth())
            if (book.needsChoice) CoverBand("?", Modifier.padding(top = BandTop))
        }
    }
}

/** Los tomos que ya tiene una serie. */
@Composable
internal fun BoxScope.SeriesBooks(covers: List<String>, box: ReviewBox?) {
    Overlapped(covers.take(MOST_BOOKS)) { index, cover, position ->
        BookCover(cover, position.movesWith(box, BoxedBook(null, index)).bookEdge())
    }
}

/** El archivo que ya estaba y el nuevo. */
@Composable
internal fun BoxScope.SameVolumeBooks(entry: ReviewEntry.SameVolume, box: ReviewBox?) {
    val position = Modifier.inBox(0.dp)
    Box(position.movesWith(box, BoxedBook(null, index = 0))) {
        BookCover(entry.volume.coverPath, Modifier.fillMaxWidth().bookEdge(), entry.seriesTitle)
        CoverBand(
            text = stringResource(R.string.review_current),
            modifier = Modifier.padding(top = BandTop),
            line = rgb(entry.volume.spineColor ?: PAPER_SPINE)
        )
    }
    Box(
        Modifier
            .inBox(BookWidth + 14.dp)
            .movesWith(box, BoxedBook(entry.book.fileId, index = 1))
    ) {
        PendingCover(entry.book, Modifier.fillMaxWidth())
        CoverBand(
            text = stringResource(R.string.review_new),
            modifier = Modifier.padding(top = BandTop),
            isNew = true
        )
    }
}

/** El libro, y detrás el hueco de la copia que sobra. */
@Composable
internal fun BoxScope.CopyBooks(entry: ReviewEntry.ExactCopy, box: ReviewBox?) {
    val book = BoxedBook(entry.book.fileId, index = 0)
    Box(
        Modifier
            .inBox(18.dp, top = (-5).dp)
            .movesWith(box, book)
            .height(BookHeight)
            .dashedBorder(LocalBookColors.current.onBackgroundSoft)
    )
    PendingCover(entry.book, Modifier.inBox(0.dp).movesWith(box, book))
}

/** Con candado si está protegido y roto si está dañado. */
@Composable
internal fun BoxScope.UnreadableBook(entry: ReviewEntry.Unreadable, box: ReviewBox?) {
    val position = Modifier.inBox(0.dp).movesWith(box, BoxedBook(entry.book.fileId, index = 0))
    when (entry.reason) {
        UnreadableReason.DAMAGED -> ClothCover(null, position.clip(TornShape))

        UnreadableReason.DRM ->
            Box(position) {
                ClothCover(null, Modifier.fillMaxWidth())
                Box(
                    modifier =
                        Modifier
                            .padding(top = BandTop)
                            .fillMaxWidth()
                            .height(32.dp)
                            .obi(LockedBand, Color.White.copy(alpha = 0.6f), lineWidth = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lock),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = Color.White
                    )
                }
            }
    }
}

/** Dónde va la faja de una portada que asoma: más abajo la taparía la caja. */
private val BandTop = 60.dp

private fun Modifier.inBox(left: Dp, top: Dp = 0.dp) =
    // El alto es el de la portada y no el del hueco: el resto queda dentro.
    padding(start = BooksStart)
        .offset(x = left, y = 3.dp + top)
        .wrapContentHeight(Alignment.Top, unbounded = true)
        .width(BookWidth)

/** De atrás adelante. Si no caben con el paso normal, se juntan más. */
@Composable
private fun <T> BoxScope.Overlapped(
    books: List<T>,
    book: @Composable (index: Int, book: T, position: Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.matchParentSize()) {
        val room = maxWidth - BooksStart - BooksEnd - BookWidth
        val step = minOf(MostStep, room / (books.size - 1).coerceAtLeast(1))
        books.forEachIndexed { index, one -> book(index, one, Modifier.inBox(step * index)) }
    }
}

/** La portada de un libro por revisar o, si no tiene, su tapa de tela con el título. */
@Composable
internal fun PendingCover(book: PendingBook, modifier: Modifier = Modifier) {
    if (book.coverPath != null) {
        BookCover(book.coverPath, modifier.bookEdge(), book.title)
    } else {
        val isUnknown = book.lookup != LookupState.DONE || book.needsCheck || book.needsChoice
        ClothCover(if (isUnknown) null else book.title, modifier, showsDoubt = isUnknown)
    }
}

/** Una tapa de tela lisa, para un libro sin portada. */
@Composable
internal fun ClothCover(
    title: String?,
    modifier: Modifier = Modifier,
    showsDoubt: Boolean = false
) {
    Box(
        modifier =
            modifier
                .aspectRatio(COVER_RATIO)
                .clip(RoundedCornerShape(2.dp, 4.dp, 4.dp, 2.dp))
                .background(Cloth)
                .weave()
                .bookEdge()
                .clearAndSetSemantics {}
                .padding(start = 10.dp, top = 8.dp, end = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        if (showsDoubt) {
            Text(
                text = "?",
                modifier = Modifier.padding(top = 18.dp),
                color = Color.White,
                fontFamily = DisplayFont,
                // Fijo: la portada no crece con la letra.
                fontSize = with(density) { 34.dp.toSp() },
                lineHeight = with(density) { 40.dp.toSp() }
            )
        } else if (title != null) {
            Text(
                text = title,
                color = Color.White,
                style = LabelStyle.copy(
                    fontSize = with(density) { 13.dp.toSp() },
                    lineHeight = with(density) { 17.dp.toSp() }
                ),
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                maxLines = 5
            )
        }
    }
}

/** La trama de la tela: rayas claras en diagonal. */
private fun Modifier.weave() = drawWithCache {
    val gap = 7.dp.toPx()
    val width = 2.dp.toPx()
    val color = Color.White.copy(alpha = 0.06f)
    onDrawBehind {
        var start = 0f
        while (start < size.width + size.height) {
            drawLine(color, Offset(start, 0f), Offset(start - size.height, size.height), width)
            start += gap
        }
    }
}

/** Le falta un trozo, arrancado de arriba abajo. */
private val TornShape: Shape =
    GenericShape { size, _ ->
        val corners =
            listOf(
                0f to 0f, 1f to 0f, 1f to 0.34f, 0.84f to 0.4f, 0.92f to 0.47f, 0.7f to 0.52f,
                0.78f to 0.6f, 0.52f to 0.62f, 0f to 1f
            )
        moveTo(0f, 0f)
        corners.forEach { (x, y) -> lineTo(x * size.width, y * size.height) }
        close()
    }

/** La faja de una portada pequeña, con una palabra. */
@Composable
internal fun CoverBand(
    text: String,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    line: Color = LocalBookColors.current.mark
) {
    val colors = LocalBookColors.current
    Box(
        modifier =
            modifier
                .clearAndSetSemantics {}
                .fillMaxWidth()
                .height(28.dp)
                .obi(
                    color = if (isNew) colors.main else Paper,
                    line = if (isNew) colors.accent else line,
                    lineWidth = 1.5.dp
                ).padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isNew) colors.onMain else TintaInk,
            fontFamily = DisplayFont,
            fontSize = with(LocalDensity.current) { 12.dp.toSp() },
            lineHeight = with(LocalDensity.current) { 16.dp.toSp() },
            maxLines = 1
        )
    }
}
