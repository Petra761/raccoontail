package app.raccoontail.backup

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.backup.LastBackup
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.rememberLateWait
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.NoticeHost
import app.raccoontail.ui.components.relativeTime
import kotlin.time.Clock

/** Solo hay una maleta: es el número con el que vuela desde su cajón. */
internal const val SUITCASE_ID = 1L

private val TextWidth = 460.dp

/** Respaldo (V34): cuándo se hizo el último, hacer otro y usar uno. */
@Composable
fun BackupScreen(
    known: BackupStatus?,
    entrance: BooksEntrance,
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val save = rememberBackupSaver(viewModel::save)
    val choose = rememberBackupPicker(viewModel::read)
    BackHandler(enabled = hasBackButton(), onBack = onBack)

    val shown = status ?: known
    val books = suitcaseBooks(shown, work, result)
    BackupResultMessage(result, snackbar, viewModel::onResultShown)
    BookTheme(palette = null) {
        BooksEntranceBox(entrance, LocalBookColors.current.background) {
            BackupContent(
                status = shown,
                work = work,
                books = books,
                snackbar = snackbar,
                onBack = onBack,
                onSave = save,
                onUse = choose
            )
        }
    }
    BackupDialogs(viewModel, onChooseOther = choose)
}

/** Al respaldar, los libros entran en la maleta. Al sumar un respaldo, salen de ella. */
@Composable
private fun suitcaseBooks(
    status: BackupStatus?,
    work: BackupWork?,
    result: BackupResult?
): SuitcaseBooks {
    val isFull = status?.last != null
    val books = remember { SuitcaseBooks(isFull) }
    val now by rememberUpdatedState(Triple(work, result, isFull))
    val animates by rememberUpdatedState(systemAnimationsEnabled())
    LaunchedEffect(books) {
        var shown: BackupResult? = null
        // Espera a que acabe un movimiento antes de empezar el siguiente.
        snapshotFlow { now }.collect { (work, result, isFull) ->
            // La fecha del respaldo se sabe antes de que termine: los libros aún no se mueven.
            if (work != null) return@collect
            if (result == null || !animates) {
                books.show(isFull)
            } else if (result != shown) {
                if (result == BackupResult.SAVED) books.pack()
                if (result == BackupResult.ADDED) {
                    books.unpack()
                    // La maleta sigue siendo la del último respaldo.
                    if (isFull) books.pack()
                }
            }
            shown = result
        }
    }
    return books
}

@Composable
internal fun BackupContent(
    status: BackupStatus?,
    work: BackupWork?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onUse: () -> Unit,
    books: SuitcaseBooks = remember(status) { SuitcaseBooks(isFull = status?.last != null) }
) {
    val colors = LocalBookColors.current
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.canScrollBackward } }
    Scaffold(
        // El fondo lo pone quien trae la maleta volando.
        containerColor = Color.Transparent,
        contentColor = colors.onBackground,
        topBar = {
            Box(Modifier.appearsWithBooks()) {
                BackTopBar(stringResource(R.string.backup_title), onBack, isScrolled)
            }
        },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .verticalScroll(scroll)
                    .padding(
                        top = 30.dp,
                        bottom = innerPadding.calculateBottomPadding() + 24.dp
                    ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Suitcase(books, Modifier.width(250.dp).fliesFromBefore(SUITCASE_ID, index = 0))
            ShelfBoard(Modifier.appearsWithBooks())
            Column(
                modifier =
                    Modifier
                        .appearsAfterBooks()
                        .widthIn(max = TextWidth)
                        .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Todavía no se sabe si hay alguno.
                if (status != null) LastBackupTexts(status.last)
                Buttons(work, onSave, onUse)
                Spacer(
                    Modifier
                        .padding(top = 26.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line)
                )
                Text(
                    text = stringResource(R.string.backup_android),
                    modifier = Modifier.padding(top = 14.dp),
                    color = colors.onBackgroundSoft,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun LastBackupTexts(last: LastBackup?) {
    Text(
        text =
            if (last == null) {
                stringResource(R.string.backup_none_title)
            } else {
                stringResource(R.string.backup_last_title, relativeTime(last.at))
            },
        modifier = Modifier.padding(top = 22.dp).semantics { heading() },
        style = SectionStyle.copy(fontSize = 20.sp, lineHeight = 27.sp),
        textAlign = TextAlign.Center
    )
    Text(
        text =
            if (last == null) {
                stringResource(R.string.backup_none)
            } else {
                stringResource(
                    R.string.backup_last,
                    pluralStringResource(
                        R.plurals.backup_volumes,
                        last.volumeCount,
                        last.volumeCount
                    ),
                    pluralStringResource(
                        R.plurals.backup_series,
                        last.seriesCount,
                        last.seriesCount
                    )
                )
            },
        modifier = Modifier.padding(top = 8.dp),
        color = LocalBookColors.current.onBackgroundSoft,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun Buttons(work: BackupWork?, onSave: () -> Unit, onUse: () -> Unit) {
    Column(
        modifier = Modifier.padding(top = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val isSaving = rememberLateWait(work == BackupWork.SAVING)
        ObiButton(
            text =
                stringResource(if (isSaving) R.string.backup_saving else R.string.backup_save),
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
            enabled = work == null
        )
        UseBackupButton(stringResource(R.string.backup_use), work, onUse)
    }
}

/** Elegir un respaldo. Si tarda en leerse o en sumarse, lo dice. */
@Composable
internal fun UseBackupButton(
    text: String,
    work: BackupWork?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLate = rememberLateWait(work == BackupWork.READING || work == BackupWork.ADDING)
    PaperButton(
        text =
            when {
                !isLate -> text
                work == BackupWork.ADDING -> stringResource(R.string.backup_adding)
                else -> stringResource(R.string.backup_reading)
            },
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = work == null
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BackupPreview() {
    RaccoonTailTheme {
        BookTheme(palette = null) {
            Box(Modifier.background(LocalBookColors.current.background)) {
                BackupContent(
                    status = BackupStatus(LastBackup(Clock.System.now(), 42, 9)),
                    work = null,
                    snackbar = remember { SnackbarHostState() },
                    onBack = {},
                    onSave = {},
                    onUse = {}
                )
            }
        }
    }
}
