package app.raccoontail.main

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.backup.BackupWork
import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.design.BookBar
import app.raccoontail.design.NoticeKind
import app.raccoontail.design.NoticeObi
import app.raccoontail.design.theme.RaccoonTailTheme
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
import app.raccoontail.ui.components.KeepAtStart
import app.raccoontail.ui.components.LogoTitle
import app.raccoontail.ui.components.NoticeHost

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
    onUseBackupClick: () -> Unit,
    onFoldersClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier,
    backupWork: BackupWork? = null
) {
    var openSheet by rememberSaveable { mutableStateOf<OpenSheet?>(null) }
    val list = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { list.canScrollBackward } }
    Scaffold(
        modifier = modifier,
        topBar = {
            BookBar(isScrolled, onBack = null, title = { LogoTitle() }) {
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
        },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        val parts = remember(shelf) { shelf?.let(::ShelfParts) }
        val above = noticesAndCards(content, shelf)
        val farewell = rememberScanFarewell(content)
        KeepAtStart(list, firstKey = above)
        // Con una hoja abierta, "Tu estante" sube para ver detrás lo que cambia.
        LaunchedEffect(openSheet, shelf?.settings, shelf?.filters) {
            if (openSheet != null) list.animateScrollToItem(above.count { it })
        }
        // El ancho se mide una vez para toda la lista, y no en cada fila.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val direction = LocalLayoutDirection.current
            val shelfWidth =
                maxWidth - ScreenMargin * 2 - innerPadding.calculateStartPadding(direction) -
                    innerPadding.calculateEndPadding(direction)
            // El hueco de abajo deja subir el estante aunque sea corto.
            val shelfPadding =
                if (openSheet == null) {
                    innerPadding
                } else {
                    innerPadding + PaddingValues(bottom = maxHeight)
                }
            // Todo se desplaza junto. innerPadding deja libre la barra superior y
            // las del sistema (la app se dibuja de borde a borde, ver MainActivity).
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = list,
                contentPadding = shelfPadding
            ) {
                when (content) {
                    is MainContent.Loading -> Unit

                    is MainContent.NoFolders, is MainContent.FirstScan, is MainContent.NoBooks ->
                        // La misma escena en los tres: así pasa de uno a otro sin cortes.
                        item(key = "scene", contentType = "scene") {
                            FirstScanScene(
                                content = content,
                                onChooseFolder = onChooseFolderClick,
                                onUseBackup = onUseBackupClick,
                                backupWork = backupWork,
                                farewell = farewell
                            )
                        }

                    is MainContent.Library -> {
                        content.folderWithoutAccess?.let { folderName ->
                            item(key = "access", contentType = "notice") {
                                NoAccessNotice(folderName, onClick = onFoldersClick)
                            }
                        }
                        if (content.missingVolumeCount > 0) {
                            item(key = "missing", contentType = "notice") {
                                MissingFilesNotice(content.missingVolumeCount, onFoldersClick)
                            }
                        }
                        content.reviewNotice?.let { notice ->
                            item(key = "review", contentType = "notice") {
                                ReviewNoticeCard(
                                    notice = notice,
                                    onClick = onReviewClick,
                                    onPlaced = { farewell.notice = it }
                                )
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
            ScanFarewellOverlay(farewell, content)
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
        (library?.missingVolumeCount ?: 0) > 0,
        library?.reviewNotice != null,
        shelf?.cards.orEmpty().isNotEmpty()
    )
}

/** Aviso de que hay algo por revisar. Tocarlo abre la revisión. */
@Composable
private fun ReviewNoticeCard(notice: ReviewNotice, onClick: () -> Unit, onPlaced: (Rect) -> Unit) {
    val text =
        when (notice) {
            is ReviewNotice.NewBooks -> R.plurals.main_review_notice
            is ReviewNotice.Suggestions -> R.plurals.main_suggestion_notice
        }
    NoticeObi(
        kind = NoticeKind.BOOKS,
        // El primer count elige singular o plural; el segundo es el número que se
        // escribe en el texto.
        text = pluralStringResource(text, notice.count, notice.count),
        onClick = onClick,
        modifier =
            Modifier
                .padding(top = 4.dp, bottom = 8.dp)
                .onPlaced { onPlaced(it.boundsInRoot()) }
    )
}

/** Aviso de que una carpeta ya no se puede leer. Tocarlo abre las carpetas. */
@Composable
private fun NoAccessNotice(folderName: String, onClick: () -> Unit) {
    NoticeObi(
        kind = NoticeKind.NO_ACCESS,
        text = stringResource(R.string.main_no_access_notice, folderName),
        onClick = onClick,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
}

/** Aviso de un estante recuperado de un respaldo. Tocarlo abre las carpetas. */
@Composable
private fun MissingFilesNotice(volumeCount: Int, onClick: () -> Unit) {
    NoticeObi(
        kind = NoticeKind.BOOKS,
        text = pluralStringResource(R.plurals.main_missing_notice, volumeCount, volumeCount),
        onClick = onClick,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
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
            onUseBackupClick = {},
            onFoldersClick = {},
            onSearchClick = {},
            onSettingsClick = {},
            onReviewClick = {}
        )
    }
}
