package app.raccoontail.settings

import android.content.res.Configuration
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.backup.BackupStatus
import app.raccoontail.backup.SUITCASE_ID
import app.raccoontail.backup.Suitcase
import app.raccoontail.data.backup.LastBackup
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.flight.CoverPlaces
import app.raccoontail.flight.LocalCoverPlaces
import app.raccoontail.flight.coverPlace
import app.raccoontail.folders.FolderLook
import app.raccoontail.folders.MiniFolder
import app.raccoontail.ignored.IgnoredCover
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.relativeTime
import kotlin.time.Clock

/** Cuántas cosas asoman como mucho de cada cajón. */
private const val MOST_FOLDERS = 4
private const val MOST_IGNORED = 6

/** Lo que tarda una carpeta en asomarse mientras se buscan libros, y en seguirla la siguiente. */
private const val PEEK_MILLIS = 620
private const val PEEK_TURN = 160

/**
 * Ajustes (V17): un mueble con un cajón para cada cosa. Cada opción llega con la función que la
 * usa.
 *
 * @param folderPlaces y las demás: dónde está lo que asoma, que sale volando a su pantalla.
 */
@Composable
fun SettingsScreen(
    folderPlaces: CoverPlaces,
    ignoredPlaces: CoverPlaces,
    backupPlaces: CoverPlaces,
    onBack: () -> Unit,
    onFoldersClick: (List<WatchedFolder>?) -> Unit,
    onIgnoredClick: (List<IgnoredFile>?) -> Unit,
    onBackupClick: (BackupStatus?) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val ignored by viewModel.ignored.collectAsStateWithLifecycle()
    val backup by viewModel.backup.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    SettingsContent(
        folders = folders,
        ignored = ignored,
        backup = backup,
        search = search,
        onBack = onBack,
        onFoldersClick = { onFoldersClick(folders) },
        onIgnoredClick = { onIgnoredClick(ignored) },
        onBackupClick = { onBackupClick(backup) },
        onSearchNow = viewModel::onSearchNow,
        folderPlaces = folderPlaces,
        ignoredPlaces = ignoredPlaces,
        backupPlaces = backupPlaces
    )
}

@Composable
internal fun SettingsContent(
    folders: List<WatchedFolder>?,
    ignored: List<IgnoredFile>?,
    backup: BackupStatus?,
    search: SearchStatus,
    onBack: () -> Unit,
    onFoldersClick: () -> Unit,
    onIgnoredClick: () -> Unit,
    onBackupClick: () -> Unit,
    onSearchNow: () -> Unit,
    folderPlaces: CoverPlaces? = null,
    ignoredPlaces: CoverPlaces? = null,
    backupPlaces: CoverPlaces? = null
) = BookTheme(palette = null) {
    val colors = LocalBookColors.current
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.canScrollBackward } }
    Scaffold(
        containerColor = colors.background,
        contentColor = colors.onBackground,
        topBar = { BackTopBar(stringResource(R.string.settings_title), onBack, isScrolled) }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .verticalScroll(scroll)
                .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_library),
                modifier =
                    Modifier
                        .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 10.dp)
                        .semantics { heading() },
                style = SectionStyle
            )
            DrawerCabinet(Modifier.padding(horizontal = 12.dp)) {
                CompositionLocalProvider(LocalCoverPlaces provides folderPlaces) {
                    FoldersDrawer(folders, search == SearchStatus.Searching, onFoldersClick)
                }
                CompositionLocalProvider(LocalCoverPlaces provides ignoredPlaces) {
                    IgnoredDrawer(ignored, onIgnoredClick)
                }
                CompositionLocalProvider(LocalCoverPlaces provides backupPlaces) {
                    BackupDrawer(backup, onBackupClick)
                }
            }
            // Sin carpetas no hay dónde buscar.
            if (!folders.isNullOrEmpty()) SearchNow(search, onSearchNow)
        }
    }
}

@Composable
private fun FoldersDrawer(
    folders: List<WatchedFolder>?,
    isSearching: Boolean,
    onClick: () -> Unit
) = Drawer(
    name = stringResource(R.string.folders_title),
    status =
        when (val count = folders?.size) {
            null -> ""
            0 -> stringResource(R.string.settings_no_folders)
            else -> pluralStringResource(R.plurals.settings_folder_count, count, count)
        },
    onClick = onClick
) {
    folders.orEmpty().take(MOST_FOLDERS).forEachIndexed { index, folder ->
        MiniFolder(
            look = remember(folder) { FolderLook(folder) },
            // Una tapa en parte a la anterior.
            modifier =
                Modifier
                    .offset(x = (-26 * index).dp)
                    .peeks(isSearching, index)
                    .coverPlace(folder.id)
        )
    }
}

@Composable
private fun IgnoredDrawer(files: List<IgnoredFile>?, onClick: () -> Unit) = Drawer(
    name = stringResource(R.string.ignored_title),
    status =
        when (val count = files?.size) {
            null -> ""
            0 -> stringResource(R.string.settings_no_ignored)
            else -> pluralStringResource(R.plurals.settings_ignored_count, count, count)
        },
    onClick = onClick
) {
    files.orEmpty().take(MOST_IGNORED).forEachIndexed { index, file ->
        IgnoredCover(
            reason = file.reason,
            // Su parte de abajo queda dentro del cajón.
            modifier =
                Modifier
                    .offset(x = (-12 * index).dp, y = 18.dp)
                    .width(54.dp)
                    .coverPlace(file.fileId)
        )
    }
}

@Composable
private fun BackupDrawer(backup: BackupStatus?, onClick: () -> Unit) = Drawer(
    name = stringResource(R.string.backup_title),
    status =
        when (val last = backup?.last) {
            null -> if (backup == null) "" else stringResource(R.string.settings_no_backup)
            else -> stringResource(R.string.settings_last_backup, relativeTime(last.at))
        },
    onClick = onClick
) {
    // Todavía no se sabe si hay alguno.
    if (backup == null) return@Drawer
    Suitcase(
        isFull = backup.last != null,
        // Su parte de abajo queda dentro del cajón.
        modifier = Modifier.offset(y = 22.dp).width(104.dp).coverPlace(SUITCASE_ID)
    )
}

/** Las carpetas se asoman por turnos mientras se buscan libros en ellas. */
@Composable
private fun Modifier.peeks(isSearching: Boolean, index: Int): Modifier {
    if (!isSearching || !systemAnimationsEnabled()) return this
    val height =
        rememberInfiniteTransition(label = "buscando").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(PEEK_MILLIS, easing = EaseInOut),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * PEEK_TURN)
                ),
            label = "asoma"
        )
    return graphicsLayer { translationY = -13.dp.toPx() * height.value }
}

@Composable
private fun SearchNow(search: SearchStatus, onClick: () -> Unit) {
    val status =
        when (search) {
            SearchStatus.NotStarted -> ""

            SearchStatus.Searching -> stringResource(R.string.settings_searching)

            SearchStatus.Failed -> stringResource(R.string.settings_search_failed)

            is SearchStatus.Finished ->
                if (search.newBookCount == 0) {
                    stringResource(R.string.settings_nothing_new)
                } else {
                    pluralStringResource(
                        R.plurals.settings_new_books,
                        search.newBookCount,
                        search.newBookCount
                    )
                }
        }
    Column(Modifier.padding(start = 18.dp, top = 14.dp, end = 18.dp)) {
        ObiButton(
            text = stringResource(R.string.settings_search_now),
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = search != SearchStatus.Searching
        )
        Text(
            text = status,
            // liveRegion: TalkBack lee el resultado en cuanto aparece.
            modifier =
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            color = LocalBookColors.current.onBackgroundSoft,
            style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp),
            textAlign = TextAlign.Center
        )
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() {
    RaccoonTailTheme {
        SettingsContent(
            folders =
                listOf(
                    WatchedFolder(1, "", "Light novels", true, 124, null),
                    WatchedFolder(2, "", "Novelas", false, 0, null)
                ),
            backup = BackupStatus(LastBackup(Clock.System.now(), 42, 9)),
            ignored = IgnoreReason.entries.map { IgnoredFile(it.ordinal.toLong(), "a.epub", it) },
            search = SearchStatus.Finished(newBookCount = 3),
            onBack = {},
            onFoldersClick = {},
            onIgnoredClick = {},
            onBackupClick = {},
            onSearchNow = {}
        )
    }
}
