package app.raccoontail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.backup.BackupDialogs
import app.raccoontail.backup.BackupResultMessage
import app.raccoontail.backup.BackupScreen
import app.raccoontail.backup.BackupViewModel
import app.raccoontail.backup.rememberBackupPicker
import app.raccoontail.data.catalog.Identification
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.domain.PendingBook
import app.raccoontail.edit.EditBooksScreen
import app.raccoontail.ending.EndOfVolumeScreen
import app.raccoontail.flight.BookFlight
import app.raccoontail.flight.BookFlightState
import app.raccoontail.flight.CoverPlaces
import app.raccoontail.flight.FlyingBook
import app.raccoontail.flight.LastTouch
import app.raccoontail.flight.LocalCoverPlaces
import app.raccoontail.flight.OpenBookViewModel
import app.raccoontail.flight.SeriesEntrance
import app.raccoontail.flight.readerTransitions
import app.raccoontail.flight.remembersTouches
import app.raccoontail.folders.FolderResultMessage
import app.raccoontail.folders.FoldersScreen
import app.raccoontail.folders.rememberFolderPicker
import app.raccoontail.identify.IdentifyDetailsScreen
import app.raccoontail.identify.IdentifySearchScreen
import app.raccoontail.identify.IdentifySubject
import app.raccoontail.identify.filesSubject
import app.raccoontail.identify.inOrderOf
import app.raccoontail.identify.subjectOf
import app.raccoontail.ignored.IgnoredFilesScreen
import app.raccoontail.main.MainScreen
import app.raccoontail.main.MainViewModel
import app.raccoontail.navigation.BackupRoute
import app.raccoontail.navigation.Corrections
import app.raccoontail.navigation.Drawers
import app.raccoontail.navigation.EditBooksRoute
import app.raccoontail.navigation.EndOfVolumeRoute
import app.raccoontail.navigation.FoldersRoute
import app.raccoontail.navigation.IdentifyDetailsRoute
import app.raccoontail.navigation.IdentifyRoute
import app.raccoontail.navigation.IgnoredFilesRoute
import app.raccoontail.navigation.MainRoute
import app.raccoontail.navigation.ReaderRoute
import app.raccoontail.navigation.ReviewGroupRoute
import app.raccoontail.navigation.ReviewRoute
import app.raccoontail.navigation.SearchRoute
import app.raccoontail.navigation.SeriesRoute
import app.raccoontail.navigation.SettingsRoute
import app.raccoontail.navigation.close
import app.raccoontail.navigation.goBack
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.navigation.open
import app.raccoontail.navigation.openInsteadOfCurrentBook
import app.raccoontail.navigation.openOrReturnTo
import app.raccoontail.navigation.replaceSeries
import app.raccoontail.navigation.sheetEdge
import app.raccoontail.navigation.sheetEnters
import app.raccoontail.navigation.sheetLeaves
import app.raccoontail.player.LyingBook
import app.raccoontail.player.MiniPlayerBar
import app.raccoontail.player.MiniPlayerViewModel
import app.raccoontail.player.isSettled
import app.raccoontail.player.rememberMiniPlayerVisibility
import app.raccoontail.reader.ReaderScreen
import app.raccoontail.reader.VolumeLinks
import app.raccoontail.review.ReviewGroupScreen
import app.raccoontail.review.ReviewMessages
import app.raccoontail.review.ReviewScreen
import app.raccoontail.review.ReviewViewModel
import app.raccoontail.review.pendingBooks
import app.raccoontail.search.SearchScreen
import app.raccoontail.search.SearchTransitions
import app.raccoontail.search.searchUnfolding
import app.raccoontail.series.SeriesScreen
import app.raccoontail.series.SeriesUiState
import app.raccoontail.settings.SettingsScreen
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.ShelfOptions
import app.raccoontail.volume.VolumeActionsViewModel
import app.raccoontail.volume.VolumeDialogs
import app.raccoontail.volume.VolumeMessages
import kotlinx.coroutines.launch

/**
 * Estructura de la app: una pantalla principal y las que se abren encima de
 * ella (ver "Mapa de navegación" en docs/interfaz-y-navegacion.md).
 *
 * Con [openRequest] abre el libro que se pidió desde fuera y avisa con [onRequestOpened].
 */
@Composable
fun RaccoonTailApp(
    openRequest: OpenRequest?,
    onRequestOpened: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
    reviewViewModel: ReviewViewModel = hiltViewModel(),
    volumeActions: VolumeActionsViewModel = hiltViewModel(),
    miniPlayer: MiniPlayerViewModel = hiltViewModel()
) {
    // Se conserva al girar el celular y cuando Android cierra la app en segundo
    // plano.
    val backStack = rememberNavBackStack(MainRoute)

    // Un libro sale volando de su sitio, y para eso hay que saber dónde está.
    val lastTouch = remember { LastTouch() }
    val shelfPlaces = remember { CoverPlaces(lastTouch) }
    val seriesPlaces = remember { CoverPlaces(lastTouch) }
    val seriesEntrance = remember { SeriesEntrance(shelfPlaces) }
    val animates = rememberUpdatedState(systemAnimationsEnabled())
    val corrections = remember { Corrections(backStack, lastTouch) { animates.value } }
    val drawers = remember { Drawers(backStack) { animates.value } }

    /** Lo que el estante ya sabe de una serie, para no esperar a la base de datos. */
    fun known(seriesId: Long): SeriesUiState? = viewModel.shelf.value?.let { shelf ->
        val series = shelf.series.find { it.id == seriesId } ?: return@let null
        SeriesUiState(series, shelf.settings.showSpines)
    }

    /** Los libros en revisión que ya se conocen, también para no esperar. */
    fun knownBooks(fileIds: List<Long>): List<PendingBook>? = reviewViewModel.entries.value
        ?.flatMap { it.pendingBooks }
        ?.inOrderOf(fileIds)
        ?.ifEmpty { null }

    fun knownSubject(target: IdentifyRoute): IdentifySubject? = if (target.fileIds.isEmpty()) {
        viewModel.shelf.value?.series?.subjectOf(target)
    } else {
        knownBooks(target.fileIds)?.let(::filesSubject)
    }

    val openBook: OpenBookViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    val bookFlight = remember { BookFlightState(scope) { animates.value } }

    /** Las portadas de la pantalla que se ve. */
    fun places() = if (backStack.last() is SeriesRoute) seriesPlaces else shelfPlaces

    // El libro tumbado del mini reproductor.
    val voicePlaces = remember { CoverPlaces(lastTouch) }

    /**
     * Abre el libro con su portada. Los que no están en la biblioteca entran como una hoja. Si ya
     * se está leyendo, como al tocar la notificación de la voz, no cambia nada.
     *
     * @param isFromPlayer se tocó en el mini reproductor.
     */
    fun openReader(bookUri: String, isFromPlayer: Boolean = false) {
        if (backStack.last() == ReaderRoute(bookUri)) return bookFlight.keepReading()
        openBook.prepare(bookUri)
        scope.launch {
            val showReader = { backStack.openInsteadOfCurrentBook(ReaderRoute(bookUri)) }
            val book = openBook.find(bookUri)
            if (book == null) {
                showReader()
            } else {
                val lying = if (isFromPlayer) voicePlaces.find(book.volume.id) else null
                bookFlight.open(book, places(), lying, showReader)
            }
        }
    }

    fun closeReader(bookUri: String) {
        scope.launch {
            val hideReader = { backStack.close(ReaderRoute(bookUri)) }
            val book = openBook.find(bookUri)
            if (book == null) {
                hideReader()
            } else {
                // Si la voz sigue, es el libro del mini reproductor.
                val lying = { voicePlaces.find(book.volume.id) }
                bookFlight.close(book, ::places, lying, hideReader)
            }
        }
    }

    fun openSeries(seriesId: Long) {
        val volumeId = known(seriesId)?.series?.currentVolume?.id ?: NO_VOLUME
        seriesEntrance.enter(volumeId, animates.value)
        backStack.open(SeriesRoute(seriesId))
    }

    LaunchedEffect(openRequest) {
        val bookUri =
            when (openRequest) {
                is OpenRequest.Book -> openRequest.uri
                OpenRequest.VoiceBook -> viewModel.voiceBookUri()
                null -> return@LaunchedEffect
            }
        if (bookUri != null) openReader(bookUri)
        onRequestOpened()
    }

    // Uno para todas las pantallas: un aviso con "Deshacer" sigue visible al cambiar de una
    // a otra.
    val snackbar = remember { SnackbarHostState() }
    ReviewMessages(reviewViewModel, snackbar)
    VolumeMessages(volumeActions, snackbar)
    VolumeDialogs(
        viewModel = volumeActions,
        onSeries = ::openSeries,
        onIdentify = { id -> corrections.identify(IdentifyRoute(volumeId = id)) }
    )

    val bookToOpen by volumeActions.bookToOpen.collectAsStateWithLifecycle()
    LaunchedEffect(bookToOpen) {
        bookToOpen?.let { bookUri ->
            openReader(bookUri)
            volumeActions.onBookOpened()
        }
    }

    // Lo mismo en el estante y en la ficha; solo cambia el menú, que desde el estante lleva
    // también a la ficha.
    fun shelfActions(fromShelf: Boolean) = ShelfActions(
        onOpen = { series, volume -> volumeActions.open(volume, series) },
        onMenu = { series, volume -> volumeActions.showMenu(series, volume, fromShelf) },
        onSeries = ::openSeries
    )

    // El lector tiene sus propios controles.
    val voice by miniPlayer.state.collectAsStateWithLifecycle()
    val playing = voice?.takeIf { backStack.last() !is ReaderRoute }
    val playerVisibility = rememberMiniPlayerVisibility(playing != null)
    Scaffold(
        modifier = Modifier.remembersTouches(lastTouch),
        bottomBar = {
            CompositionLocalProvider(LocalCoverPlaces provides voicePlaces) {
                MiniPlayerBar(
                    state = playing,
                    visibility = playerVisibility,
                    // El libro que va o viene del lector lo tapa: no hace falta que se mueva.
                    slides = bookFlight.flight == BookFlight.None,
                    onOpen = { voice?.let { openReader(it.bookUri, isFromPlayer = true) } },
                    onPlayPause = miniPlayer::playPause,
                    onStop = miniPlayer::stop
                )
            }
        },
        // De la barra de Android se encarga cada pantalla.
        contentWindowInsets = WindowInsets(0)
    ) { playerHeight ->
        // Mientras sube o baja, pasa por encima de la pantalla.
        val spaceForPlayer = if (playerVisibility.isSettled) playerHeight else PaddingValues()
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.goBack() },
            transitionSpec = { sheetEnters() },
            popTransitionSpec = { sheetLeaves() },
            predictivePopTransitionSpec = { sheetLeaves() },
            // Cada pantalla abierta guarda su propio estado (desplazamiento de
            // listas, ViewModel...) y lo pierde al cerrarse.
            entryDecorators =
                listOf(
                    rememberSpaceForPlayer(spaceForPlayer),
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator()
                ),
            // Qué pantalla corresponde a cada ruta. Las pantallas no conocen la
            // navegación: solo avisan de lo que se tocó.
            entryProvider =
                entryProvider {
                    entry<MainRoute> {
                        val content by viewModel.content.collectAsStateWithLifecycle()
                        val shelf by viewModel.shelf.collectAsStateWithLifecycle()
                        val folderResult by viewModel.folderResult.collectAsStateWithLifecycle()
                        FolderResultMessage(folderResult, snackbar, viewModel::onFolderResultShown)

                        val actions = remember(volumeActions) { shelfActions(fromShelf = true) }
                        val chooseFolder = rememberFolderPicker(viewModel::onFolderPicked)

                        // Quien estrena celular empieza por su respaldo.
                        val backups: BackupViewModel = hiltViewModel()
                        val backupWork by backups.work.collectAsStateWithLifecycle()
                        val backupResult by backups.result.collectAsStateWithLifecycle()
                        val chooseBackup = rememberBackupPicker(backups::read)
                        BackupResultMessage(backupResult, snackbar, backups::onResultShown)
                        BackupDialogs(backups, onChooseOther = chooseBackup)

                        CompositionLocalProvider(LocalCoverPlaces provides shelfPlaces) {
                            MainScreen(
                                content = content,
                                shelf = shelf,
                                shelfActions = actions,
                                shelfOptions =
                                    ShelfOptions(
                                        onView = viewModel::setView,
                                        onOrder = viewModel::setOrder,
                                        onShowSpines = viewModel::setShowSpines,
                                        onFilters = viewModel::setFilters
                                    ),
                                snackbar = snackbar,
                                onChooseFolderClick = chooseFolder,
                                onUseBackupClick = chooseBackup,
                                backupWork = backupWork,
                                onFoldersClick = { drawers.openFolders() },
                                onSearchClick = { backStack.open(SearchRoute) },
                                onSettingsClick = { backStack.open(SettingsRoute) },
                                onReviewClick = { backStack.open(ReviewRoute) }
                            )
                        }
                    }
                    entry<SearchRoute>(metadata = SearchTransitions) {
                        val unfolded =
                            searchUnfolding(
                                isCovered =
                                    SearchRoute in backStack && backStack.last() != SearchRoute
                            )
                        CompositionLocalProvider(LocalCoverPlaces provides shelfPlaces) {
                            SearchScreen(
                                actions =
                                    remember(volumeActions) { shelfActions(fromShelf = true) },
                                onReviewClick = { backStack.open(ReviewRoute) },
                                onBack = { backStack.goBack() },
                                snackbar = snackbar,
                                unfolded = { unfolded.value }
                            )
                        }
                    }
                    entry<SeriesRoute>(metadata = seriesEntrance.metadata) { route ->
                        CompositionLocalProvider(LocalCoverPlaces provides seriesPlaces) {
                            SeriesScreen(
                                seriesId = route.seriesId,
                                onBack = { backStack.goBack() },
                                actions =
                                    remember(volumeActions) { shelfActions(fromShelf = false) },
                                onIdentify = {
                                    corrections.identify(IdentifyRoute(seriesId = route.seriesId))
                                },
                                onFinishSeries = { volumeActions.finishSeries(route.seriesId) },
                                onRemove = { series ->
                                    volumeActions.removeSeries(series) {
                                        backStack.openOrReturnTo(MainRoute)
                                    }
                                },
                                snackbar = snackbar,
                                entrance = seriesEntrance,
                                known = remember(route) { known(route.seriesId) }
                            )
                        }
                    }
                    entry<ReaderRoute>(
                        metadata = FullScreen + remember { bookFlight.readerTransitions() }
                    ) { route ->
                        BackHandler(enabled = hasBackButton()) { closeReader(route.bookUri) }
                        ReaderScreen(
                            bookUri = route.bookUri,
                            onReady = bookFlight::onPageReady,
                            onBack = { closeReader(route.bookUri) },
                            links =
                                VolumeLinks(
                                    onEnd = { id -> backStack.open(EndOfVolumeRoute(id)) },
                                    onChooseFile = volumeActions::chooseFile,
                                    onIdentify = { id ->
                                        corrections.identify(IdentifyRoute(volumeId = id))
                                    }
                                )
                        )
                    }
                    entry<EndOfVolumeRoute> { route ->
                        EndOfVolumeScreen(
                            volumeId = route.volumeId,
                            onBack = { backStack.goBack() },
                            onStart = { volume -> volumeActions.open(volume) },
                            onLibrary = { backStack.openOrReturnTo(MainRoute) }
                        )
                    }
                    entry<ReviewRoute> {
                        CompositionLocalProvider(
                            LocalCoverPlaces provides corrections.reviewPlaces
                        ) {
                            ReviewScreen(
                                viewModel = reviewViewModel,
                                snackbar = snackbar,
                                onBack = { backStack.goBack() },
                                onOpenGroup = corrections::openGroup,
                                onEdit = corrections::editByHand,
                                onIdentify = { corrections.identify(IdentifyRoute(it)) },
                                onIdentifySeries = { seriesId ->
                                    corrections.identify(IdentifyRoute(seriesId = seriesId))
                                }
                            )
                        }
                    }
                    entry<ReviewGroupRoute>(metadata = corrections.group.metadata) { route ->
                        CompositionLocalProvider(
                            LocalCoverPlaces provides corrections.groupPlaces
                        ) {
                            ReviewGroupScreen(
                                fileIds = route.fileIds,
                                viewModel = reviewViewModel,
                                snackbar = snackbar,
                                entrance = corrections.group,
                                onBack = { corrections.close(route) },
                                // Se cierra sola al aprobar todo: se quita ella y no la que esté
                                // encima.
                                onFinish = {
                                    corrections.group.vanish()
                                    backStack.close(route)
                                },
                                onBookClick = { bookUri -> backStack.open(ReaderRoute(bookUri)) },
                                onEdit = corrections::editByHand,
                                onIdentify = { corrections.identify(IdentifyRoute(it)) }
                            )
                        }
                    }
                    entry<EditBooksRoute>(metadata = corrections.edit.metadata) { route ->
                        CompositionLocalProvider(
                            LocalCoverPlaces provides corrections.editPlaces
                        ) {
                            EditBooksScreen(
                                fileIds = route.fileIds,
                                known = remember(route) { knownBooks(route.fileIds) },
                                entrance = corrections.edit,
                                onClose = { corrections.close(route) },
                                onSaved = corrections::finish,
                                onSearchInCatalog = {
                                    corrections.identify(IdentifyRoute(route.fileIds))
                                }
                            )
                        }
                    }
                    entry<IdentifyRoute>(metadata = corrections.search.metadata) { route ->
                        val editByHand = { corrections.editByHand(route.fileIds) }
                        CompositionLocalProvider(
                            LocalCoverPlaces provides corrections.searchPlaces
                        ) {
                            IdentifySearchScreen(
                                target = route,
                                known = remember(route) { knownSubject(route) },
                                entrance = corrections.search,
                                onClose = { corrections.close(route) },
                                onWorkClick = { entryId, books ->
                                    corrections.choose(route, entryId, books)
                                },
                                onEditByHand = editByHand.takeIf { route.fileIds.isNotEmpty() }
                            )
                        }
                    }
                    entry<IdentifyDetailsRoute>(metadata = corrections.details.metadata) { route ->
                        val onIdentified: (Identification?) -> Unit = { done ->
                            corrections.finish()
                            done?.goneSeriesId?.let { backStack.replaceSeries(it, done.seriesId) }
                        }
                        IdentifyDetailsScreen(
                            target = route.target,
                            entryId = route.entryId,
                            known = remember(route) { knownSubject(route.target) },
                            entrance = corrections.details,
                            onBack = { corrections.close(route) },
                            onFilesSaved = corrections::finish,
                            onSaveSeries = { seriesId, title ->
                                reviewViewModel.identifySeries(
                                    seriesId,
                                    route.entryId,
                                    title,
                                    onIdentified
                                )
                            },
                            onSaveVolume = { volumeId, title, number ->
                                reviewViewModel.identifyVolume(
                                    volumeId,
                                    route.entryId,
                                    title,
                                    number,
                                    onIdentified
                                )
                            }
                        )
                    }
                    entry<SettingsRoute> {
                        SettingsScreen(
                            folderPlaces = drawers.folderPlaces,
                            ignoredPlaces = drawers.ignoredPlaces,
                            backupPlaces = drawers.backupPlaces,
                            onBack = { backStack.goBack() },
                            onFoldersClick = drawers::openFolders,
                            onIgnoredClick = drawers::openIgnored,
                            onBackupClick = drawers::openBackup
                        )
                    }
                    entry<BackupRoute>(metadata = drawers.backup.metadata) { route ->
                        BackupScreen(
                            known = drawers.knownBackup,
                            entrance = drawers.backup,
                            onBack = { drawers.close(route) }
                        )
                    }
                    entry<IgnoredFilesRoute>(metadata = drawers.ignored.metadata) { route ->
                        IgnoredFilesScreen(
                            known = drawers.knownIgnored,
                            entrance = drawers.ignored,
                            onBack = { drawers.close(route) }
                        )
                    }
                    entry<FoldersRoute>(metadata = drawers.folders.metadata) { route ->
                        FoldersScreen(
                            known = drawers.knownFolders,
                            entrance = drawers.folders,
                            onBack = { drawers.close(route) }
                        )
                    }
                }
        )
    }

    // Encima de todo, también de la barra del mini reproductor.
    FlyingBook(
        state = bookFlight,
        lyingBook = { voice?.let { LyingBook(it) } },
        onCancel = { isReaderOpen ->
            openBook.forget()
            if (isReaderOpen) backStack.goBack()
        }
    )
}

private const val FULL_SCREEN = "pantalla completa"

/** Ninguna portada tiene este número: el libro llega desde fuera de la pantalla. */
private const val NO_VOLUME = -1L

/** Para las pantallas sobre las que nunca se ve el mini reproductor. */
private val FullScreen = mapOf<String, Any>(FULL_SCREEN to true)

/**
 * Deja sitio al mini reproductor debajo de cada pantalla. El lector no se achica ni mientras se
 * cierra: repartiría otra vez el texto y cambiaría la página guardada.
 */
@Composable
private fun rememberSpaceForPlayer(space: PaddingValues): NavEntryDecorator<NavKey> {
    val currentSpace by rememberUpdatedState(space)
    return remember {
        NavEntryDecorator { entry ->
            if (FULL_SCREEN in entry.metadata) {
                Box(Modifier.sheetEdge()) { entry.Content() }
            } else {
                Box(Modifier.sheetEdge().padding(currentSpace).consumeWindowInsets(currentSpace)) {
                    entry.Content()
                }
            }
        }
    }
}
