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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.data.book.OpenBookError
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator

/** Lector (V21). [bookUri] es la dirección del archivo que dio Android al elegirlo. */
@Composable
fun ReaderScreen(bookUri: String, onBack: () -> Unit) {
    val viewModel =
        hiltViewModel<ReaderViewModel, ReaderViewModel.Factory> { it.create(bookUri) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Al salir, cambiar de app o apagar la pantalla deja de contar el tiempo de lectura.
    LifecycleStartEffect(viewModel) { onStopOrDispose { viewModel.onHidden() } }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val state = uiState) {
            ReaderUiState.Loading -> LoadingBook()

            is ReaderUiState.Failed -> OpenBookFailed(state.error, onBack)

            is ReaderUiState.Reading ->
                Book(state = state, viewModel = viewModel, onBack = onBack)
        }
    }
}

/** El libro abierto: páginas, controles que aparecen encima e índice. */
@Composable
private fun Book(state: ReaderUiState.Reading, viewModel: ReaderViewModel, onBack: () -> Unit) {
    var controlsVisible by rememberSaveable { mutableStateOf(false) }
    var tocVisible by rememberSaveable { mutableStateOf(false) }
    val pagesController = remember { EpubPagesController() }
    val scope = rememberCoroutineScope()

    // Salta a otra parte del libro, recordando la página actual para poder volver.
    fun jumpTo(link: Link) {
        viewModel.onJump()
        pagesController.goTo(link)
    }

    // MainActivity es una FragmentActivity: el lector de Readium la necesita.
    val activity = LocalActivity.current as FragmentActivity
    SystemBars(activity = activity, visible = controlsVisible || tocVisible)

    fun listenFromHere() {
        // Los controles taparían el texto que se va a leer. Queda la barra de voz.
        controlsVisible = false
        scope.launch { viewModel.onListen(from = pagesController.firstVisibleParagraph()) }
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
                    controller = pagesController,
                    activity = activity,
                    onPageChanged = viewModel::onPageChanged,
                    onEndShown = viewModel::onEndShown,
                    onPageTurned = viewModel::onBrowsed,
                    onCenterTap = { controlsVisible = !controlsVisible },
                    onLinkTap = { link, footnote ->
                        scope.launch {
                            // Las notas se leen sin moverse. Los demás enlaces sí saltan.
                            if (!viewModel.showNote(link.url(), footnote)) jumpTo(link)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Los controles van encima de las páginas, sin quitarles sitio: si las
                // encogieran, el texto se volvería a repartir al mostrarlos.
                // (Nombre completo: aquí Kotlin elegiría la versión para columnas.)
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible,
                    modifier = Modifier.align(Alignment.TopCenter),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    TopControls(title = state.title, onBack = onBack)
                }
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
                            ReturnButton(
                                returnTo = returnTo,
                                onClick = {
                                    pagesController.goTo(returnTo)
                                    viewModel.onReturned()
                                }
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = controlsVisible,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        BottomControls(
                            progress = state.progress,
                            onTocClick = { tocVisible = true },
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

        if (tocVisible) {
            BackHandler { tocVisible = false }
            TableOfContentsScreen(
                title = state.title,
                entries = state.toc,
                currentIndex = state.currentTocIndex,
                onEntryClick = { entry ->
                    jumpTo(entry.link)
                    tocVisible = false
                    controlsVisible = false
                },
                onClose = { tocVisible = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopControls(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.reader_ic_arrow_back),
                    contentDescription = stringResource(R.string.reader_back)
                )
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
    )
}

@Composable
private fun BottomControls(progress: Float, onTocClick: () -> Unit, onListenClick: (() -> Unit)?) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Encima de la barra de voz no hace falta: ella ya deja el sitio.
                    .then(
                        if (onListenClick != null) Modifier.navigationBarsPadding() else Modifier
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                // Gris: con el color por defecto, azul, la barra parece siempre llena.
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onTocClick) { Text(stringResource(R.string.reader_toc)) }
                if (onListenClick != null) {
                    TextButton(onClick = onListenClick) {
                        Text(stringResource(R.string.reader_voice_listen))
                    }
                }
                Text(text = formatPercent(progress), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Deshace un salto: lleva de nuevo a la página que se estaba leyendo. */
@Composable
private fun ReturnButton(returnTo: Locator, onClick: () -> Unit) {
    val progress = returnTo.locations.totalProgression?.toFloat() ?: 0f
    Button(onClick = onClick, modifier = Modifier.padding(8.dp)) {
        Text(stringResource(R.string.reader_return, formatPercent(progress)))
    }
}

@Composable
private fun LoadingBook() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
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
        Button(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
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
