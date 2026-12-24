package app.raccoontail.main

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.ShelfFiltersSheet
import app.raccoontail.shelf.ShelfOptions
import app.raccoontail.shelf.ShelfParts
import app.raccoontail.shelf.ShelfUiState
import app.raccoontail.shelf.ShelfViewSheet
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.shelfSection
import app.raccoontail.shelf.shelfUiState
import app.raccoontail.ui.components.AnimatedLogo
import app.raccoontail.ui.components.CenteredMessage
import app.raccoontail.ui.components.KeepAtStart
import app.raccoontail.ui.components.LogoTitle
import app.raccoontail.ui.theme.RaccoonTailTheme

/** Alto mínimo de lo que se toca, como pide Material 3. */
private val MinTouchHeight = 48.dp

/** Las hojas que se abren sobre el estante. */
private enum class OpenSheet {
    VIEW,
    FILTERS
}

/**
 * Pantalla principal (V01 a V04): lo que falta para tener biblioteca o, si ya la hay, el
 * aviso de revisión, "Continúa leyendo" y el estante.
 *
 * Las pestañas Todo, Libros y Manga llegan con el manga (decisión 3 de
 * docs/interfaz-y-navegacion.md) y van sobre el estante.
 *
 * @param shelf es `null` mientras se lee de la base de datos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    content: MainContent,
    shelf: ShelfUiState?,
    shelfActions: ShelfActions,
    shelfOptions: ShelfOptions,
    snackbar: SnackbarHostState,
    onChooseFolderClick: () -> Unit,
    onFoldersClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var openSheet by rememberSaveable { mutableStateOf<OpenSheet?>(null) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { LogoTitle() },
                actions = {
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.main_search)
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.main_settings)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        val parts = remember(shelf) { shelf?.let(::ShelfParts) }
        val list = rememberLazyListState()
        KeepAtStart(list, firstKey = noticesAndCards(content, shelf))
        // El ancho se mide una vez para toda la lista, y no en cada fila.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val direction = LocalLayoutDirection.current
            val shelfWidth =
                maxWidth - ScreenMargin * 2 - innerPadding.calculateStartPadding(direction) -
                    innerPadding.calculateEndPadding(direction)
            // Todo se desplaza junto. innerPadding deja libre la barra superior y
            // las del sistema (la app se dibuja de borde a borde, ver MainActivity).
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = list,
                contentPadding = innerPadding
            ) {
                when (content) {
                    is MainContent.Loading -> Unit

                    is MainContent.NoFolders -> item { NoFoldersMessage(onChooseFolderClick) }

                    is MainContent.FirstScan -> item { FirstScanMessage(content) }

                    is MainContent.NoBooks ->
                        item { NoBooksMessage(content.folderName, onChooseFolderClick) }

                    is MainContent.Library -> {
                        content.folderWithoutAccess?.let { folderName ->
                            item(key = "access", contentType = "notice") {
                                NoAccessNotice(folderName, onClick = onFoldersClick)
                            }
                        }
                        content.reviewNotice?.let { notice ->
                            item(key = "review", contentType = "notice") {
                                ReviewNoticeCard(notice, onClick = onReviewClick)
                            }
                        }
                        if (shelf != null && parts != null) {
                            shelfSection(
                                shelf = shelf,
                                parts = parts,
                                availableWidth = shelfWidth,
                                actions = shelfActions,
                                onFilters = shelfOptions.onFilters,
                                onViewClick = { openSheet = OpenSheet.VIEW },
                                onFilterClick = { openSheet = OpenSheet.FILTERS }
                            )
                        }
                    }
                }
            }
        }
    }

    if (shelf == null) return
    when (openSheet) {
        OpenSheet.VIEW ->
            ShelfViewSheet(
                settings = shelf.settings,
                onView = shelfOptions.onView,
                onOrder = shelfOptions.onOrder,
                onShowSpines = shelfOptions.onShowSpines,
                onDismiss = { openSheet = null }
            )

        OpenSheet.FILTERS ->
            ShelfFiltersSheet(
                filters = shelf.filters,
                seriesCount = shelf.series.size,
                onFilters = shelfOptions.onFilters,
                onDismiss = { openSheet = null }
            )

        null -> Unit
    }
}

/** Qué hay encima del estante: los avisos y "Continúa leyendo" aparecen y desaparecen. */
private fun noticesAndCards(content: MainContent, shelf: ShelfUiState?): List<Boolean> {
    val library = content as? MainContent.Library
    return listOf(
        library?.folderWithoutAccess != null,
        library?.reviewNotice != null,
        shelf?.cards.orEmpty().isNotEmpty()
    )
}

/** Primera vez (V02): qué hacer para tener libros. */
@Composable
private fun NoFoldersMessage(onChooseFolderClick: () -> Unit) {
    CenteredMessage(
        title = stringResource(R.string.main_no_folders_title),
        message = stringResource(R.string.main_no_folders),
        image = { FolderImage() },
        action = {
            Button(onClick = onChooseFolderClick) {
                Text(stringResource(R.string.main_choose_folder))
            }
        }
    )
}

/** Primera revisión (V03): por dónde va. */
@Composable
private fun FirstScanMessage(scan: MainContent.FirstScan) {
    CenteredMessage(
        title = stringResource(R.string.main_first_scan_title, scan.folderName),
        message = stringResource(R.string.main_first_scan),
        image = { AnimatedLogo(Modifier.width(120.dp)) },
        action = {
            if (scan.total == 0) {
                LinearProgressIndicator()
            } else {
                LinearProgressIndicator(progress = { scan.done.toFloat() / scan.total })
                Text(
                    pluralStringResource(
                        R.plurals.main_first_scan_count,
                        scan.total,
                        scan.done,
                        scan.total
                    )
                )
            }
        }
    )
}

/** Carpeta sin EPUB (V04): por qué no hay libros y qué hacer. */
@Composable
private fun NoBooksMessage(folderName: String?, onChooseFolderClick: () -> Unit) {
    CenteredMessage(
        title =
            if (folderName == null) {
                stringResource(R.string.main_no_books_title_several)
            } else {
                stringResource(R.string.main_no_books_title, folderName)
            },
        message = stringResource(R.string.main_no_books),
        image = { FolderImage() },
        action = {
            Button(onClick = onChooseFolderClick) {
                Text(stringResource(R.string.main_choose_other_folder))
            }
        }
    )
}

@Composable
private fun FolderImage() {
    Icon(
        painter = painterResource(R.drawable.ic_folder),
        contentDescription = null,
        modifier = Modifier.size(48.dp),
        tint = MaterialTheme.colorScheme.primary
    )
}

/** Aviso de que hay algo por revisar. Tocarlo abre la revisión. */
@Composable
private fun ReviewNoticeCard(notice: ReviewNotice, onClick: () -> Unit) {
    val text =
        when (notice) {
            is ReviewNotice.NewBooks -> R.plurals.main_review_notice
            is ReviewNotice.Suggestions -> R.plurals.main_suggestion_notice
        }
    Notice(
        // El primer count elige singular o plural; el segundo es el número que se
        // escribe en el texto.
        text = pluralStringResource(text, notice.count, notice.count),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick
    )
}

/** Aviso de que una carpeta ya no se puede leer. Tocarlo abre las carpetas. */
@Composable
private fun NoAccessNotice(folderName: String, onClick: () -> Unit) {
    Notice(
        text = stringResource(R.string.main_no_access_notice, folderName),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        onClick = onClick
    )
}

@Composable
private fun Notice(text: String, containerColor: Color, contentColor: Color, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 8.dp),
        colors =
            CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = MinTouchHeight)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = text, modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null
            )
        }
    }
}

/** Un ejemplo de cada estado de la pantalla. */
private class PreviewContents : PreviewParameterProvider<MainContent> {
    override val values =
        sequenceOf(
            MainContent.NoFolders,
            MainContent.FirstScan("Light novels", done = 40, total = 124),
            MainContent.NoBooks("Documentos"),
            MainContent.Library(newBookCount = 3, folderWithoutAccess = "Manga")
        )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MainScreenPreview(@PreviewParameter(PreviewContents::class) content: MainContent) {
    RaccoonTailTheme {
        MainScreen(
            content = content,
            shelf = shelfUiState(previewShelf(), ShelfSettings(), ShelfFilters()),
            shelfActions = ShelfActions({ _, _ -> }, { _, _ -> }, {}),
            shelfOptions = ShelfOptions({}, {}, {}, {}),
            snackbar = remember { SnackbarHostState() },
            onChooseFolderClick = {},
            onFoldersClick = {},
            onSearchClick = {},
            onSettingsClick = {},
            onReviewClick = {}
        )
    }
}
