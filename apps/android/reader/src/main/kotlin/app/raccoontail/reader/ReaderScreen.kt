package app.raccoontail.reader

import android.icu.text.NumberFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.data.book.OpenBookError
import app.raccoontail.design.AnimatedLogo
import app.raccoontail.design.BookTheme
import app.raccoontail.design.ObiButton
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.rememberLateWait
import app.raccoontail.domain.BookPalette
import app.raccoontail.domain.ShelfVolume
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

/** Lo que siguen a la vista las guías después de mover una regla. */
private val GUIDES_STAY = 700.milliseconds

/** Lo que se puede hacer desde el lector con el tomo que se lee, en otras pantallas. */
class VolumeLinks(
    val onEnd: (volumeId: Long) -> Unit,
    val onChooseFile: (volume: ShelfVolume) -> Unit,
    val onIdentify: (volumeId: Long) -> Unit
)

/**
 * Lector (V21). [bookUri] es la dirección del archivo que dio Android al elegirlo.
 *
 * @param onReady ya se ve la primera página, o el aviso de que el libro no se puede abrir.
 */
@Composable
fun ReaderScreen(bookUri: String, onBack: () -> Unit, links: VolumeLinks, onReady: () -> Unit) {
    val viewModel =
        hiltViewModel<ReaderViewModel, ReaderViewModel.Factory> { it.create(bookUri) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val isReady by viewModel.isReady.collectAsStateWithLifecycle()
    val currentOnReady by rememberUpdatedState(onReady)
    LaunchedEffect(isReady) { if (isReady) currentOnReady() }

    // Al salir, cambiar de app o apagar la pantalla deja de contar el tiempo de lectura.
    LifecycleStartEffect(viewModel) { onStopOrDispose { viewModel.onHidden() } }

    // Mientras se lee, todo toma los colores de la portada del tomo.
    val volume = (uiState as? ReaderUiState.Reading)?.inLibrary?.volume
    val palette = rememberBookPalette(volume?.spineColor, volume?.accentColor)
    BookTheme(palette) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when (val state = uiState) {
                ReaderUiState.Loading -> LoadingBook()

                is ReaderUiState.Failed -> OpenBookFailed(state.error, onBack)

                is ReaderUiState.Reading ->
                    Book(
                        state = state,
                        palette = palette,
                        viewModel = viewModel,
                        onBack = onBack,
                        links = links
                    )
            }
        }
    }
}

/** El libro abierto: páginas, controles que aparecen encima e índice. */
@Composable
private fun Book(
    state: ReaderUiState.Reading,
    palette: BookPalette?,
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    links: VolumeLinks
) {
    var controlsVisible by rememberSaveable { mutableStateOf(false) }
    var tocVisible by rememberSaveable { mutableStateOf(false) }
    var appearanceVisible by rememberSaveable { mutableStateOf(false) }
    // La ilustración abierta en el visor, por su lugar en el libro.
    var openIllustration by rememberSaveable { mutableStateOf<Int?>(null) }
    // Se tocó antes de tener la lista: se abre en cuanto llegue.
    var tappedImage by remember { mutableStateOf<Url?>(null) }
    LaunchedEffect(tappedImage, state.illustrations) {
        val illustrations = state.illustrations ?: return@LaunchedEffect
        openIllustration = illustrations.positionOf(tappedImage) ?: openIllustration
        tappedImage = null
    }
    val preferences =
        remember(state.settings, palette) { state.settings.toEpubPreferences(palette) }
    val pagesController = remember { EpubPagesController() }
    val sheetPlace = remember { SheetPlace() }
    val transition = remember { PageTransition(sheetPlace) }
    // Lo que se cambia con una regla de la hoja de apariencia. Las guías lo señalan un momento
    // más después de soltar.
    var measuring by remember { mutableStateOf<Measuring?>(null) }
    LaunchedEffect(measuring, state.settings) {
        if (measuring?.isDragging == false) {
            delay(GUIDES_STAY)
            measuring = null
        }
    }
    val scope = rememberCoroutineScope()

    // Salta a otra parte del libro, recordando la página actual para poder volver.
    fun jumpTo(link: Link) {
        viewModel.onJump()
        pagesController.goTo(link)
    }

    // MainActivity es una FragmentActivity: el lector de Readium la necesita.
    val activity = LocalActivity.current as FragmentActivity
    SystemBars(
        activity = activity,
        visible = (controlsVisible || tocVisible) && openIllustration == null
    )

    fun listenFromHere() {
        // Los controles taparían el texto que se va a leer. Queda la barra de voz.
        controlsVisible = false
        scope.launch { viewModel.onListen(from = pagesController.firstVisibleParagraph()) }
    }

    LaunchedEffect(appearanceVisible, pagesController.fragment) {
        if (appearanceVisible) pagesController.holdPlace() else pagesController.releasePlace()
    }

    // Las páginas siguen a la voz, salvo que se esté hojeando.
    val sentence = state.voice?.sentence
    val pagesReady = pagesController.fragment != null
    LaunchedEffect(sentence, state.followingVoice, pagesReady) {
        if (sentence != null && state.followingVoice) pagesController.goTo(sentence)
    }
    LaunchedEffect(sentence, pagesReady) { pagesController.highlightVoice(sentence) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                EpubPages(
                    publication = state.publication,
                    initialLocator = state.locator,
                    preferences = preferences,
                    controller = pagesController,
                    activity = activity,
                    onFirstPageShown = viewModel::onFirstPageShown,
                    onPageChanged = viewModel::onPageChanged,
                    onPageMeasured = viewModel::onPageMeasured,
                    onEndShown = viewModel::onEndShown,
                    onPageTurned = viewModel::onBrowsed,
                    onPastEnd = {
                        scope.launch { viewModel.finishedVolume()?.let(links.onEnd) }
                    },
                    onCenterTap = { controlsVisible = !controlsVisible },
                    onImageTap = { image ->
                        val illustrations = state.illustrations
                        // Un adorno pequeño no es una ilustración: el toque es de la página.
                        val isIllustration =
                            illustrations == null || illustrations.positionOf(image) != null
                        if (isIllustration) tappedImage = image
                        isIllustration
                    },
                    onLinkTap = { link, footnote ->
                        scope.launch {
                            // Las notas se leen sin moverse. Los demás enlaces sí saltan.
                            if (!viewModel.showNote(link.url(), footnote)) jumpTo(link)
                        }
                    },
                    transition = transition,
                    modifier = Modifier.fillMaxSize()
                )
                PageGuides(
                    what = measuring?.what,
                    measure = pagesController.measure,
                    modifier = Modifier.fillMaxSize()
                )
                transition.Overlay(Modifier.fillMaxSize())

                // Los controles van encima de las páginas, sin quitarles sitio: si las
                // encogieran, el texto se volvería a repartir al mostrarlos.
                // (Nombre completo: aquí Kotlin elegiría la versión para columnas.)
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible,
                    modifier = Modifier.align(Alignment.TopCenter),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ReaderTopBar(
                        title = state.title,
                        chapter = state.chapter,
                        inLibrary = state.inLibrary,
                        isPageMarked = state.isPageMarked,
                        onBack = onBack,
                        onRibbonClick = {
                            scope.launch {
                                pagesController.visiblePage()?.let(viewModel::onRibbonTapped)
                            }
                        },
                        onChooseFile = { state.inLibrary?.volume?.let(links.onChooseFile) },
                        onIdentify = { state.inLibrary?.volume?.id?.let(links.onIdentify) }
                    )
                }
                PageRibbon(
                    isMarked = state.isPageMarked,
                    controlsVisible = controlsVisible,
                    modifier = Modifier.align(Alignment.TopEnd)
                )
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.voice != null) {
                        // Ocupa el lugar de "Volver a donde estabas": los dos deshacen un
                        // salto.
                        if (!state.followingVoice) {
                            BrowsingButtons(
                                onListenFromHere = ::listenFromHere,
                                onGoToVoice = viewModel::onGoToVoice,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    } else {
                        state.returnTo?.let { returnTo ->
                            ReturnMark(
                                text = returnText(state, returnTo),
                                onReturn = {
                                    pagesController.goTo(returnTo)
                                    viewModel.onReturned()
                                },
                                onDismiss = viewModel::onReturnDismissed,
                                modifier =
                                    Modifier
                                        .align(Alignment.Start)
                                        .padding(bottom = if (controlsVisible) 12.dp else 28.dp)
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        ReaderBottomBar(
                            chapter = state.chapter,
                            progress = state.progress,
                            sections = state.sections,
                            onSeek = { point ->
                                scope.launch {
                                    val place = viewModel.locatorAt(point) ?: return@launch
                                    viewModel.onJump()
                                    pagesController.goTo(place)
                                }
                            },
                            onTocClick = { tocVisible = true },
                            onAppearanceClick = {
                                // Se ve el texto mientras se cambia.
                                controlsVisible = false
                                appearanceVisible = true
                            },
                            // Con la voz encendida se maneja desde su barra.
                            onListenClick = if (state.voice == null) ::listenFromHere else null
                        )
                    }
                }
            }

            // La barra de voz sí quita sitio a las páginas: taparía el texto que se lee.
            state.voice?.let { voice ->
                VoiceBar(
                    voice = voice,
                    chapter = state.voiceChapter,
                    onPlayPause = viewModel::onPlayPause,
                    onNextSpeed = viewModel::onNextVoiceSpeed,
                    onStop = viewModel::onStopVoice
                )
            }
        }

        state.voiceFailure?.let { failure ->
            VoiceFailureDialog(
                failure = failure,
                onRetry = ::listenFromHere,
                onClose = viewModel::onVoiceFailureClosed
            )
        }

        state.note?.let { note ->
            NoteSheet(
                note = note,
                onGoToNote = {
                    viewModel.onNoteClosed()
                    viewModel.onJump()
                    pagesController.goTo(note.target)
                },
                onClose = viewModel::onNoteClosed
            )
        }

        if (appearanceVisible) {
            AppearanceSheet(
                settings = state.settings,
                palette = palette,
                place = sheetPlace,
                onChange = viewModel::onSettingsChanged,
                onMeasure = { measuring = it },
                onClose = {
                    appearanceVisible = false
                    measuring = null
                }
            )
        }

        if (tocVisible) {
            BackHandler { tocVisible = false }
            BookIndex(
                title = state.title,
                inLibrary = state.inLibrary,
                entries = state.toc,
                currentIndex = state.currentTocIndex,
                startOf = { entry -> state.fileStarts.getOrNull(entry.readingOrderIndex ?: -1) },
                bookmarks = state.bookmarks,
                chapterOf = state::chapterAt,
                onEntryClick = { entry ->
                    jumpTo(entry.link)
                    tocVisible = false
                    controlsVisible = false
                },
                onBookmarkClick = { bookmark ->
                    viewModel.onJump()
                    pagesController.goTo(bookmark.locator)
                    tocVisible = false
                    controlsVisible = false
                },
                onBookmarkDelete = viewModel::onBookmarkDeleted,
                onBookmarkRestore = viewModel::onBookmarkRestored,
                onClose = { tocVisible = false }
            )
        }

        val illustrations = state.illustrations
        openIllustration?.takeIf { illustrations != null && it in illustrations.indices }?.let {
            IllustrationViewer(
                illustrations = illustrations.orEmpty(),
                first = it,
                load = { image -> state.publication.loadIllustration(image.href) },
                loadBackground = { image ->
                    viewerBackground(state.publication.illustrationColors(image.href))
                },
                onClose = { openIllustration = null }
            )
        }
    }
}

/** "Volver a Capítulo 3" o, si no se salió del capítulo, "Volver al 12 %". */
@Composable
private fun returnText(state: ReaderUiState.Reading, returnTo: Locator): String {
    val chapter = state.chapterAt(returnTo)
    if (chapter != null && chapter != state.chapter) {
        return stringResource(R.string.reader_return_chapter, chapter)
    }
    val progress = returnTo.locations.totalProgression?.toFloat() ?: 0f
    return stringResource(R.string.reader_return_percent, formatPercent(progress))
}

@Composable
private fun LoadingBook() {
    // Casi siempre se abre antes de que haga falta enseñar nada.
    if (!rememberLateWait(isWaiting = true)) return
    val waiting = stringResource(R.string.reader_opening)
    Box(
        modifier =
            Modifier.fillMaxSize().clearAndSetSemantics {
                contentDescription = waiting
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedLogo(Modifier.width(158.dp))
    }
}

@Composable
private fun OpenBookFailed(error: OpenBookError, onBack: () -> Unit) {
    val message =
        when (error) {
            OpenBookError.UNREADABLE -> R.string.reader_error_unreadable
            OpenBookError.UNSUPPORTED -> R.string.reader_error_unsupported
            OpenBookError.PROTECTED -> R.string.reader_error_protected
        }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        ObiButton(stringResource(R.string.reader_back), onClick = onBack)
    }
}

/**
 * Oculta la hora y los botones de Android mientras se lee, para que el texto ocupe
 * toda la pantalla. Deslizar desde el borde los trae un momento.
 */
@Composable
private fun SystemBars(activity: FragmentActivity, visible: Boolean) {
    val window = activity.window
    val systemBars = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }

    DisposableEffect(systemBars, visible) {
        systemBars.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            systemBars.show(WindowInsetsCompat.Type.systemBars())
        } else {
            systemBars.hide(WindowInsetsCompat.Type.systemBars())
        }
        // Al salir del lector vuelven, porque las demás pantallas las usan.
        onDispose { systemBars.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** Escribe [fraction] (de 0 a 1) como lo hace cada idioma: "60 %" o "60%". */
@Composable
internal fun formatPercent(fraction: Float): String {
    val locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getPercentInstance(locale).format(fraction)
}
