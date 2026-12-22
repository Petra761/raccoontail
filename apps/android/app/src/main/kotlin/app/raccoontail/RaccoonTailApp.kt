package app.raccoontail

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
import app.raccoontail.main.MainScreen
import app.raccoontail.main.rememberBookPicker
import app.raccoontail.main.sampleMainUiState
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
import app.raccoontail.voice.VoiceService

/**
 * Estructura de la app: una pantalla principal y las que se abren encima de
 * ella (ver "Mapa de navegación" en docs/interfaz-y-navegacion.md).
 *
 * Con [openVoiceBook] abre el libro que lee la voz y avisa con [onVoiceBookOpened].
 */
@Composable
fun RaccoonTailApp(openVoiceBook: Boolean, onVoiceBookOpened: () -> Unit) {
    // Se conserva al girar el celular y cuando Android cierra la app en segundo
    // plano.
    val backStack = rememberNavBackStack(MainRoute)

    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(openVoiceBook) {
        if (!openVoiceBook) return@LaunchedEffect
        VoiceSettingsRepository.create(appContext).bookUri()?.let { bookUri ->
            backStack.open(ReaderRoute(bookUri))
        }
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
                    val context = LocalContext.current
                    val lastBook by
                        remember { ReadingPositionRepository.create(context).lastBook }
                            .collectAsStateWithLifecycle(initialValue = null)
                    val pickBook =
                        rememberBookPicker { bookUri -> backStack.open(ReaderRoute(bookUri)) }

                    MainScreen(
                        state = sampleMainUiState(),
                        lastBookTitle = lastBook?.title,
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
                        voiceService = ComponentName(appContext, VoiceService::class.java),
                        onBack = { backStack.goBack() }
                    )
                }
                entry<ReviewRoute> { ReviewScreen(onBack = { backStack.goBack() }) }
                entry<SettingsRoute> { SettingsScreen(onBack = { backStack.goBack() }) }
            }
    )
}
