package app.raccoontail.edit

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.series.CoverColors
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperField
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.identify.BookStack
import app.raccoontail.identify.MOST_ON_STAGE
import app.raccoontail.identify.Stage
import app.raccoontail.identify.StageCoverWidth
import app.raccoontail.identify.StagePlace
import app.raccoontail.identify.StageStep
import app.raccoontail.identify.SubjectCover
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.SaveBar
import app.raccoontail.ui.components.VolumeField
import app.raccoontail.ui.components.VolumeHelp
import app.raccoontail.ui.components.formArea
import app.raccoontail.ui.currentLocale

/** Conserva lo escrito al girar el celular. */
private val BookFormSaver =
    listSaver<BookForm, String>(
        save = { listOf(it.title, it.kind.name, it.author, it.volume) },
        restore = { (title, kind, author, volume) ->
            BookForm(title, SeriesKind.valueOf(kind), author, volume)
        }
    )

/**
 * Completar datos (V16): corrige lo que la app propuso para un libro o para todo un grupo.
 * En un grupo, cada archivo conserva su tomo.
 *
 * @param known los libros, si ya se conocen, para que lleguen a la vez que la pantalla.
 */
@Composable
fun EditBooksScreen(
    fileIds: List<Long>,
    known: List<PendingBook>?,
    entrance: BooksEntrance,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onSearchInCatalog: () -> Unit,
    viewModel: EditBooksViewModel =
        hiltViewModel<EditBooksViewModel, EditBooksViewModel.Factory> { it.create(fileIds, known) }
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val colors by viewModel.colors.collectAsStateWithLifecycle()

    // Se aprobaron o se borraron mientras la app estaba cerrada.
    LaunchedEffect(books) { if (books?.isEmpty() == true) onClose() }
    BackHandler(enabled = hasBackButton(), onBack = onClose)

    EditBooksContent(
        books = books.orEmpty(),
        colors = colors,
        onClose = onClose,
        onSearchInCatalog = onSearchInCatalog,
        onSave = { form -> viewModel.save(form, onSaved) },
        frame = { content ->
            BooksEntranceBox(entrance, LocalBookColors.current.background, content)
        }
    )
}

/** @param frame lo que envuelve la pantalla, ya con los colores de la portada. */
@Composable
internal fun EditBooksContent(
    books: List<PendingBook>,
    colors: CoverColors?,
    onClose: () -> Unit,
    onSearchInCatalog: () -> Unit,
    onSave: (BookForm) -> Unit,
    frame: @Composable (content: @Composable () -> Unit) -> Unit = { it() }
) = BookTheme(rememberBookPalette(colors?.spine, colors?.accent)) {
    frame {
        val scroll = rememberScrollState()
        val isScrolled by remember { derivedStateOf { scroll.canScrollBackward } }
        val locale = currentLocale()
        // Se crea con los libros ya leídos. Si Android cerró la app, tardan un poco en llegar, y
        // entonces se recupera lo que se había escrito.
        val form =
            if (books.isEmpty()) {
                null
            } else {
                rememberSaveable(stateSaver = BookFormSaver) {
                    mutableStateOf(bookForm(books, locale))
                }
            }
        Scaffold(
            // El fondo lo pone quien trae los libros volando.
            containerColor = Color.Transparent,
            contentColor = LocalBookColors.current.onBackground,
            topBar = {
                Box(Modifier.appearsWithBooks()) {
                    BackTopBar(
                        title = stringResource(R.string.edit_title),
                        onBack = onClose,
                        isScrolled = isScrolled
                    )
                }
            },
            bottomBar = {
                if (form != null) SaveBar(form.value.canSave) { onSave(form.value) }
            }
        ) { innerPadding ->
            if (form == null) return@Scaffold
            Column(Modifier.fillMaxSize().formArea(innerPadding).verticalScroll(scroll)) {
                Stage {
                    StagePlace {
                        BookStack(
                            covers = books.take(MOST_ON_STAGE).map(::SubjectCover),
                            title = form.value.title,
                            coverWidth = StageCoverWidth,
                            step = StageStep
                        )
                    }
                }
                Fields(books, form.value, { form.value = it }, onSearchInCatalog)
            }
        }
    }
}

@Composable
private fun Fields(
    books: List<PendingBook>,
    form: BookForm,
    onChange: (BookForm) -> Unit,
    onSearchInCatalog: () -> Unit
) {
    Column(
        modifier =
            Modifier
                .appearsAfterBooks()
                .padding(horizontal = ScreenMargin)
                .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EditedFiles(books)
        PaperButton(
            text = stringResource(R.string.edit_search_catalog),
            onClick = onSearchInCatalog,
            modifier = Modifier.fillMaxWidth(),
            isSmall = true,
            icon = painterResource(R.drawable.ic_search)
        )
        PaperField(
            value = form.title,
            // Crece con el título, pero sigue siendo uno: pulsar "Intro" no abre otra línea.
            onValueChange = { onChange(form.copy(title = it.replace('\n', ' '))) },
            label = stringResource(R.string.edit_book_title),
            error = if (form.hasTitle) null else stringResource(R.string.edit_title_missing),
            singleLine = false,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                )
        )
        KindField(form.kind) { onChange(form.copy(kind = it)) }
        PaperField(
            value = form.author,
            onValueChange = { onChange(form.copy(author = it)) },
            label = stringResource(R.string.edit_author),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
        )
        if (books.size == 1) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FieldLabel(stringResource(R.string.edit_volume))
                VolumeField(form.volume, onChange = { onChange(form.copy(volume = it)) })
                VolumeHelp(listOf(form.volume), Modifier.padding(top = 4.dp))
            }
        }
        Text(
            text = stringResource(R.string.edit_help),
            color = LocalBookColors.current.onBackgroundSoft,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Recuerda qué se está corrigiendo. */
@Composable
private fun EditedFiles(books: List<PendingBook>) {
    val single = books.singleOrNull()
    if (single != null) {
        FileName(single.fileName, Modifier.fillMaxWidth(), TextAlign.Center)
    } else {
        Text(
            text = pluralStringResource(R.plurals.edit_several_files, books.size, books.size),
            modifier = Modifier.fillMaxWidth(),
            color = LocalBookColors.current.onBackgroundSoft,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(name = "Claro", locale = "es", heightDp = 900)
@Preview(
    name = "Oscuro",
    locale = "es",
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Letra grande", locale = "es", heightDp = 900, fontScale = 2f)
@Composable
private fun EditBooksPreview() {
    RaccoonTailTheme {
        EditBooksContent(
            books =
                listOf(
                    PendingBook(
                        fileId = 1,
                        uri = "",
                        fileName = "x91k.epub",
                        title = "Mi novela favorita",
                        volumeNumber = 1.0,
                        kind = SeriesKind.LIGHT_NOVEL
                    )
                ),
            colors = null,
            onClose = {},
            onSearchInCatalog = {},
            onSave = {},
            frame = { Surface(color = LocalBookColors.current.background, content = it) }
        )
    }
}
