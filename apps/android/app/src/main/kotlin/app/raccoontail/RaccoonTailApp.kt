package app.raccoontail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.folders.FolderResultMessage
import app.raccoontail.folders.FoldersScreen
import app.raccoontail.folders.rememberFolderPicker
import app.raccoontail.main.MainScreen
import app.raccoontail.main.MainViewModel
import app.raccoontail.main.rememberBookPicker
import app.raccoontail.navigation.FoldersRoute
import app.raccoontail.navigation.MainRoute
import app.raccoontail.navigation.ReaderRoute
import app.raccoontail.navigation.ReviewRoute
import app.raccoontail.navigation.SearchRoute
import app.raccoontail.navigation.SeriesRoute
import app.raccoontail.navigation.SettingsRoute
import app.raccoontail.navigation.goBack
import app.raccoontail.navigation.open
import app.raccoontail.reader.ReaderScreen
import app.raccoontail.review.ReviewScreen
import app.raccoontail.search.SearchScreen
import app.raccoontail.series.SeriesScreen
import app.raccoontail.settings.SettingsScreen

/**
 * Estructura de la app: una pantalla principal y las que se abren encima de
 * ella (ver "Mapa de navegación" en docs/interfaz-y-navegacion.md).
 *
 * Con [openVoiceBook] abre el libro que lee la voz y avisa con [onVoiceBookOpened].
 */
@Composable
fun RaccoonTailApp(
    openVoiceBook: Boolean,
    onVoiceBookOpened: () -> Unit,
    viewModel: MainViewModel = hiltViewModel()
) {
    // Se conserva al girar el celular y cuando Android cierra la app en segundo
    // plano.
    val backStack = rememberNavBackStack(MainRoute)

    LaunchedEffect(openVoiceBook) {
        if (!openVoiceBook) return@LaunchedEffect
        viewModel.voiceBookUri()?.let { bookUri -> backStack.open(ReaderRoute(bookUri)) }
        onVoiceBookOpened()
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.goBack() },
        // Cada pantalla abierta guarda su propio estado (desplazamiento de
        // listas, ViewModel...) y lo pierde al cerrarse.
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
        // Qué pantalla corresponde a cada ruta. Las pantallas no conocen la
        // navegación: solo avisan de lo que se tocó.
        entryProvider =
            entryProvider {
                entry<MainRoute> {
                    // Entrada provisional al lector, hasta que exista la biblioteca.
                    val lastBook by viewModel.lastBook.collectAsStateWithLifecycle()
                    val pickBook =
                        rememberBookPicker { bookUri -> backStack.open(ReaderRoute(bookUri)) }

                    val content by viewModel.content.collectAsStateWithLifecycle()
                    val folderResult by viewModel.folderResult.collectAsStateWithLifecycle()
                    val snackbar = remember { SnackbarHostState() }
                    FolderResultMessage(folderResult, snackbar, viewModel::onFolderResultShown)

                    MainScreen(
                        content = content,
                        lastBookTitle = lastBook?.title,
                        snackbar = snackbar,
                        onChooseFolderClick = rememberFolderPicker(viewModel::onFolderPicked),
                        onFoldersClick = { backStack.open(FoldersRoute) },
                        onOpenBookClick = pickBook,
                        onLastBookClick = {
                            lastBook?.let { book -> backStack.open(ReaderRoute(book.uri)) }
                        },
                        onSearchClick = { backStack.open(SearchRoute) },
                        onSettingsClick = { backStack.open(SettingsRoute) },
                        onReviewClick = { backStack.open(ReviewRoute) },
                        onSeriesClick = { seriesId -> backStack.open(SeriesRoute(seriesId)) }
                    )
                }
                entry<SearchRoute> { SearchScreen(onBack = { backStack.goBack() }) }
                // La ficha usará route.seriesId cuando haya series que cargar.
                entry<SeriesRoute> { SeriesScreen(onBack = { backStack.goBack() }) }
                entry<ReaderRoute> { route ->
                    ReaderScreen(
                        bookUri = route.bookUri,
                        onBack = { backStack.goBack() }
                    )
                }
                entry<ReviewRoute> {
                    ReviewScreen(
                        onBack = { backStack.goBack() },
                        onBookClick = { bookUri -> backStack.open(ReaderRoute(bookUri)) }
                    )
                }
                entry<SettingsRoute> {
                    SettingsScreen(
                        onBack = { backStack.goBack() },
                        onFoldersClick = { backStack.open(FoldersRoute) }
                    )
                }
                entry<FoldersRoute> { FoldersScreen(onBack = { backStack.goBack() }) }
            }
    )
}
