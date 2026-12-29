package app.raccoontail.reader

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.data.book.TocEntry
import app.raccoontail.data.reading.Bookmark
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.NoticeBand
import app.raccoontail.design.Obi
import app.raccoontail.design.RibbonMark
import app.raccoontail.design.tab
import app.raccoontail.design.theme.DisplayFont
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator

private val EntryStyle = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp)

private val BodyStyle = TextStyle(fontSize = 15.sp, lineHeight = 23.sp)

/** Índice (V22): los capítulos y las páginas marcadas, cada cosa en su solapa. */
@Composable
internal fun BookIndex(
    title: String,
    inLibrary: BookInLibrary?,
    entries: List<TocEntry>,
    currentIndex: Int?,
    startOf: (TocEntry) -> Float?,
    bookmarks: List<Bookmark>,
    chapterOf: (Locator) -> String?,
    onEntryClick: (TocEntry) -> Unit,
    onBookmarkClick: (Bookmark) -> Unit,
    onBookmarkDelete: (Bookmark) -> Unit,
    onBookmarkRestore: (Bookmark) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalBookColors.current
    var showsBookmarks by rememberSaveable { mutableStateOf(false) }
    val notices = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deleted = stringResource(R.string.reader_bookmark_deleted)
    val undo = stringResource(R.string.reader_undo)

    fun delete(bookmark: Bookmark) {
        onBookmarkDelete(bookmark)
        scope.launch {
            // El aviso es siempre del último que se borró.
            notices.currentSnackbarData?.dismiss()
            val answer = notices.showSnackbar(deleted, undo, duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) onBookmarkRestore(bookmark)
        }
    }

    // Surface y no Box: los toques en los huecos no llegan a la página de debajo.
    Surface(Modifier.fillMaxSize(), color = colors.paper, contentColor = colors.onPaper) {
        Box {
            Column {
                IndexHeader(title, inLibrary, onClose)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .padding(horizontal = 12.dp)
                            .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IndexTab(
                        text = stringResource(R.string.reader_index_chapters),
                        isSelected = !showsBookmarks,
                        onClick = { showsBookmarks = false }
                    )
                    IndexTab(
                        text = stringResource(R.string.reader_index_bookmarks, bookmarks.size),
                        isSelected = showsBookmarks,
                        onClick = { showsBookmarks = true }
                    )
                }
                when {
                    showsBookmarks && bookmarks.isEmpty() -> NoBookmarks()

                    showsBookmarks ->
                        BookmarkList(bookmarks, chapterOf, onBookmarkClick, onDelete = ::delete)

                    entries.isEmpty() ->
                        Text(
                            text = stringResource(R.string.reader_toc_empty),
                            style = BodyStyle,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp)
                        )

                    else -> ChapterList(entries, currentIndex, startOf, onEntryClick)
                }
            }
            SnackbarHost(
                hostState = notices,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp)
            ) { NoticeBand(it) }
        }
    }
}

/** Cabecera, como la barra del lector: el número del tomo va en la faja. */
@Composable
private fun IndexHeader(title: String, inLibrary: BookInLibrary?, onClose: () -> Unit) {
    val colors = LocalBookColors.current
    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
        BookHeader(
            inLibrary = inLibrary,
            modifier = Modifier.fillMaxWidth().background(colors.background),
            icon = R.drawable.reader_ic_close,
            iconDescription = stringResource(R.string.reader_toc_close),
            onIconClick = onClose
        ) {
            Text(
                text = inLibrary?.series?.title ?: title,
                style = LabelStyle.copy(fontSize = 17.sp, lineHeight = 24.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IndexTab(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val colors = LocalBookColors.current
    Text(
        text = text,
        style = LabelStyle.copy(fontSize = 15.sp),
        modifier =
            Modifier
                .tab(
                    paper = if (isSelected) colors.paper else colors.paperStrong,
                    edge = if (isSelected) colors.mark else colors.line
                ).selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .heightIn(min = if (isSelected) 54.dp else 48.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
    )
}

@Composable
private fun ChapterList(
    entries: List<TocEntry>,
    currentIndex: Int?,
    startOf: (TocEntry) -> Float?,
    onEntryClick: (TocEntry) -> Unit
) {
    // Se abre con el capítulo actual ya a la vista, y el anterior encima.
    val listState =
        rememberLazyListState(
            initialFirstVisibleItemIndex = ((currentIndex ?: 0) - 1).coerceAtLeast(0)
        )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = listPadding(top = 12.dp)
    ) {
        itemsIndexed(entries) { index, entry ->
            val row = Modifier.fillMaxWidth().clickable { onEntryClick(entry) }
            if (index == currentIndex) {
                Obi(modifier = row) {
                    ChapterRow(entry, startOf(entry), isCurrent = true)
                }
            } else {
                Box(row) { ChapterRow(entry, startOf(entry), isCurrent = false) }
            }
        }
    }
}

/** Una línea, como en los índices de papel: el nombre, los puntos y dónde empieza. */
@Composable
private fun ChapterRow(entry: TocEntry, start: Float?, isCurrent: Boolean) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (isCurrent) 64.dp else 56.dp)
            // Cada nivel entra un poco más, para distinguir los subcapítulos.
            .padding(start = 20.dp + 16.dp * entry.level, end = 20.dp)
            .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    val dots = LocalBookColors.current.line
    BoxWithConstraints(Modifier.weight(1f)) {
        val lineEnd = constraints.maxWidth.toFloat()
        Column(
            // Siempre queda sitio para unos pocos puntos.
            Modifier.padding(end = 24.dp).drawBehind {
                if (start != null && !isCurrent) drawDots(size.width + 10.dp.toPx(), lineEnd, dots)
            }
        ) {
            Text(entry.title, style = EntryStyle)
            if (isCurrent) {
                Text(
                    text = stringResource(R.string.reader_index_here),
                    style = LabelStyle.copy(fontSize = 13.sp, lineHeight = 18.sp)
                )
            }
        }
    }
    if (start != null) {
        Text(
            text = formatPercent(start),
            style = NumberStyle.copy(fontSize = 14.sp, lineHeight = 22.sp)
        )
    }
}

/** Los puntos que llevan del nombre al número. */
private fun DrawScope.drawDots(start: Float, end: Float, color: Color) {
    val dot = 2.dp.toPx()
    drawLine(
        color = color,
        start = Offset(start, center.y),
        end = Offset(end, center.y),
        strokeWidth = dot,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dot, dot * 1.5f))
    )
}

@Composable
private fun BookmarkList(
    bookmarks: List<Bookmark>,
    chapterOf: (Locator) -> String?,
    onClick: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(top = 12.dp)
    ) {
        items(bookmarks, key = { it.id }) { bookmark ->
            BookmarkRow(
                bookmark = bookmark,
                chapter = chapterOf(bookmark.locator),
                onClick = { onClick(bookmark) },
                onDelete = { onDelete(bookmark) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    chapter: String?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = bookmark.locator.locations.totalProgression?.toFloat() ?: 0f
    val phrase = bookmark.label ?: stringResource(R.string.reader_illustration)
    Row(modifier = modifier.fillMaxWidth().clickable(onClick = onClick)) {
        RibbonMark(
            height = 62.dp,
            width = 18.dp,
            modifier = Modifier.padding(start = 20.dp)
        )
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp, top = 8.dp, bottom = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (chapter != null) {
                    Text(
                        text = chapter,
                        style = EntryStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).alignByBaseline()
                    )
                }
                Text(
                    text = formatPercent(progress),
                    style = NumberStyle.copy(fontSize = 13.sp, lineHeight = 22.sp),
                    modifier = Modifier.alignByBaseline()
                )
            }
            Text(
                text = phrase,
                color = LocalBookColors.current.onPaperSoft,
                // Es texto del libro: va con letra de libro.
                style = BodyStyle.copy(fontFamily = FontFamily.Serif),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        IndexButton(
            icon = R.drawable.reader_ic_delete,
            description = stringResource(R.string.reader_bookmark_delete, phrase),
            onClick = onDelete,
            modifier = Modifier.padding(end = 8.dp)
        )
    }
}

@Composable
private fun IndexButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) = IconButton(onClick = onClick, modifier = modifier) {
    Icon(painter = painterResource(icon), contentDescription = description)
}

/** Una hoja con su cinta puesta, y cómo se hace. */
@Composable
private fun NoBookmarks() {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MarkedSheet(Modifier.padding(bottom = 16.dp))
        Text(
            text = stringResource(R.string.reader_bookmarks_empty_title),
            style = TextStyle(fontFamily = DisplayFont, fontSize = 20.sp, lineHeight = 28.sp),
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.reader_bookmarks_empty_text),
            color = LocalBookColors.current.onPaperSoft,
            style = BodyStyle.copy(fontSize = 16.sp, lineHeight = 24.sp),
            textAlign = TextAlign.Center
        )
    }
}

/** La última línea se puede subir por encima de los botones de Android. */
@Composable
private fun listPadding(top: Dp): PaddingValues {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(top = top, bottom = bottom + 24.dp)
}
