package app.raccoontail.review

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.obi
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.flight.part
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BottomBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.NoticeHost
import app.raccoontail.ui.volumeName

private const val COLUMNS = 3

/**
 * Grupo en revisión (V12): cada archivo con su tomo, para comprobarlos antes de aprobar.
 * Tocar la portada lo abre; tocar la faja, con su lápiz, lo corrige.
 */
@Composable
fun ReviewGroupScreen(
    fileIds: List<Long>,
    viewModel: ReviewViewModel,
    snackbar: SnackbarHostState,
    entrance: BooksEntrance,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onEdit: (fileIds: List<Long>) -> Unit,
    onIdentify: (fileIds: List<Long>) -> Unit
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val group = entries?.groupOf(fileIds)
    val animates = systemAnimationsEnabled()

    val finished = entries != null && group == null
    val leave = {
        entrance.leave(animates)
        onBack()
    }
    BackHandler(enabled = hasBackButton() && !finished, onBack = leave)

    BookTheme(palette = null) {
        BooksEntranceBox(entrance, LocalBookColors.current.background) {
            ReviewGroupContent(
                group = group,
                isFinished = finished,
                snackbar = snackbar,
                onBack = leave,
                onBookClick = onBookClick,
                onEdit = onEdit,
                onIdentify = onIdentify,
                // En la revisión se ve cómo se va la caja.
                onFinish = {
                    entrance.vanish()
                    onBack()
                },
                onApprove = { books ->
                    // Si queda alguno, los demás saltan aquí mismo.
                    viewModel.approve(books, showsMove = books.size == group?.books?.size)
                }
            )
        }
    }
}

/**
 * @param isFinished no queda nada que revisar aquí. Se avisa con [onFinish] cuando los libros que se
 *   acaban de aprobar han terminado de saltar.
 */
@Composable
internal fun ReviewGroupContent(
    group: ReviewEntry.SeriesGroup?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onEdit: (fileIds: List<Long>) -> Unit,
    onIdentify: (fileIds: List<Long>) -> Unit,
    onApprove: (List<PendingBook>) -> Unit,
    isFinished: Boolean = false,
    onFinish: () -> Unit = {}
) {
    // Los que se aprueban siguen a la vista hasta que han saltado.
    var jump by remember { mutableStateOf<Jump?>(null) }
    jump?.let { current ->
        LaunchedEffect(current) {
            current.motion.run()
            jump = null
        }
    }
    LaunchedEffect(isFinished, jump == null) { if (isFinished && jump == null) onFinish() }
    val shown = jump?.group ?: group
    val gridState = rememberLazyGridState()
    val isScrolled by remember { derivedStateOf { gridState.canScrollBackward } }
    Scaffold(
        // El fondo lo pone quien trae los libros volando.
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onBackground,
        topBar = {
            Box(Modifier.appearsWithBooks()) {
                BackTopBar(shown?.title.orEmpty(), onBack, isScrolled, WorkTitleStyle)
            }
        },
        bottomBar = {
            if (shown != null) {
                Box(Modifier.appearsWithBooks()) {
                    GroupButtons(
                        approvableCount = shown.approvable.size,
                        enabled = jump == null,
                        onIdentify = { onIdentify(shown.books.map { it.fileId }) },
                        onApprove = {
                            val books = shown.approvable
                            if (books.size < shown.books.size) jump = Jump(shown, books)
                            onApprove(books)
                        }
                    )
                }
            }
        },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        val isLarge = LocalDensity.current.fontScale > LARGE_TEXT
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isLarge) 1 else COLUMNS),
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            state = gridState,
            contentPadding =
                PaddingValues(
                    start = 11.dp,
                    top = 8.dp,
                    end = 11.dp,
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            if (shown == null) return@LazyVerticalGrid
            shown.books.firstNotNullOfOrNull { it.secondTitle }?.let { secondTitle ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = secondTitle,
                        modifier =
                            Modifier.appearsAfterBooks().padding(start = 5.dp, bottom = 8.dp),
                        color = LocalBookColors.current.onBackgroundSoft
                    )
                }
            }
            itemsIndexed(shown.books, key = { _, book -> book.fileId }) { index, book ->
                val volume =
                    VolumeInReview(
                        book = book,
                        index = index,
                        isRepeated = shown.isRepeated(book),
                        jump = jump?.motion?.takeIf { book.fileId in it.books }
                    )
                val onOpen = { onBookClick(book.uri) }
                val onCorrect = { onEdit(listOf(book.fileId)) }
                if (isLarge) {
                    VolumeInRow(volume, onOpen, onCorrect)
                } else {
                    VolumeInColumn(volume, onOpen, onCorrect)
                }
            }
        }
    }
}

/** Los tomos de [group] que se aprobaron y están saltando. */
private class Jump(val group: ReviewEntry.SeriesGroup, books: List<PendingBook>) {
    val motion = BoxMotion(BoxMove.JUMP, books.mapTo(mutableSetOf()) { it.fileId }, next = group)
}

private class VolumeInReview(
    val book: PendingBook,
    val index: Int,
    val isRepeated: Boolean,
    private val jump: BoxMotion?
) {
    /** La portada y su faja, que saltan juntas. */
    fun Modifier.jumps() = if (jump == null) {
        this
    } else {
        graphicsLayer { jump(jump.bookProgress(index, jump.elapsed.value), index) }
    }

    /** Lo que no salta. */
    fun Modifier.fades() = if (jump == null) {
        this
    } else {
        graphicsLayer { alpha = 1 - part(jump.elapsed.value, 0f, 160f) }
    }
}

/** La portada en su repisa, con la faja por delante. */
@Composable
private fun VolumeInColumn(volume: VolumeInReview, onOpen: () -> Unit, onEdit: () -> Unit) =
    with(volume) {
        Column {
            Box(Modifier.padding(horizontal = 5.dp).jumps()) {
                OpenableCover(volume, onOpen, Modifier.padding(horizontal = 1.dp).fillMaxWidth())
                VolumeBand(
                    book = book,
                    onEdit = onEdit,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .appearsAfterBooks()
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                )
            }
            Column(Modifier.appearsAfterBooks().fades()) {
                ShelfBoard()
                Details(
                    volume,
                    Modifier.padding(start = 5.dp, top = 6.dp, end = 5.dp, bottom = 16.dp)
                )
            }
        }
    }

/** Con la letra grande no cabe la faja sobre la portada: va al lado. */
@Composable
private fun VolumeInRow(volume: VolumeInReview, onOpen: () -> Unit, onEdit: () -> Unit) =
    with(volume) {
        Column(Modifier.padding(bottom = 16.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 5.dp).jumps(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OpenableCover(volume, onOpen, Modifier.width(112.dp))
                Column(Modifier.weight(1f).appearsAfterBooks().padding(bottom = 8.dp)) {
                    VolumeBand(book, onEdit, Modifier.fillMaxWidth().heightIn(min = 64.dp))
                    Details(volume, Modifier.padding(top = 8.dp))
                }
            }
            ShelfBoard(Modifier.appearsAfterBooks().fades())
        }
    }

@Composable
private fun OpenableCover(volume: VolumeInReview, onOpen: () -> Unit, modifier: Modifier) {
    val book = volume.book
    PendingCover(
        book = book,
        modifier =
            modifier
                .fliesFromBefore(book.fileId, volume.index)
                .clickable(
                    onClickLabel = stringResource(R.string.review_open_book),
                    role = Role.Button,
                    onClick = onOpen
                ).semantics { contentDescription = book.fileName }
    )
}

/** Qué tomo es. En ocre si hay que comprobarlo. Tocarla lo corrige. */
@Composable
private fun VolumeBand(book: PendingBook, onEdit: () -> Unit, modifier: Modifier) {
    val volume = volumeName(book.volumeNumber, stringResource(R.string.volume_unknown))
    val text = if (book.needsCheck) stringResource(R.string.review_check_volume, volume) else volume
    val edit = stringResource(R.string.review_edit, book.fileName)
    val color = if (book.needsCheck) Color.White else TintaInk
    Row(
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onEdit)
                .semantics(mergeDescendants = true) { contentDescription = "$text. $edit" }
                .obi(
                    color = if (book.needsCheck) ToCheck else Paper,
                    line = if (book.needsCheck) ToCheckLine else LocalBookColors.current.mark
                ).padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            color = color,
            style =
                if (book.needsCheck) {
                    LabelStyle.copy(fontSize = 13.sp, lineHeight = 16.sp)
                } else {
                    SectionStyle.copy(fontSize = 15.sp, lineHeight = 20.sp)
                }
        )
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = color
        )
    }
}

private val ToCheck = Color(0xFF7A5200)
private val ToCheckLine = Color(0xFFF6D784)

@Composable
private fun Details(volume: VolumeInReview, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FileName(volume.book.fileName)
        if (volume.isRepeated) {
            Text(
                text = stringResource(R.string.review_repeated),
                color = LocalBookColors.current.onBackgroundSoft,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun GroupButtons(
    approvableCount: Int,
    enabled: Boolean,
    onIdentify: () -> Unit,
    onApprove: () -> Unit
) = BottomBar {
    PaperButton(
        text = stringResource(R.string.review_identify),
        onClick = onIdentify,
        isSmall = true,
        enabled = enabled
    )
    // Lo dudoso no se aprueba con el grupo: hay que corregirlo o confirmarlo.
    ObiButton(
        text = stringResource(R.string.review_approve_some, approvableCount),
        onClick = onApprove,
        isSmall = true,
        enabled = enabled && approvableCount > 0
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReviewGroupPreview() {
    fun book(id: Long, volumeNumber: Double?) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "m4k3ine00$id.epub",
        title = "Make Heroine ga Oosugiru!",
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL,
        needsCheck = volumeNumber == null
    )
    RaccoonTailTheme {
        Surface {
            ReviewGroupContent(
                group =
                    ReviewEntry.SeriesGroup(
                        title = "Make Heroine ga Oosugiru!",
                        seriesId = null,
                        books = listOf(book(1, 1.0), book(2, 2.0), book(3, 2.0), book(4, null))
                    ),
                snackbar = remember { SnackbarHostState() },
                onBack = {},
                onBookClick = {},
                onEdit = {},
                onIdentify = {},
                onApprove = {}
            )
        }
    }
}
