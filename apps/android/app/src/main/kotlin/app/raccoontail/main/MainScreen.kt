package app.raccoontail.main

import android.content.res.Configuration
import android.icu.text.NumberFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.ui.theme.RaccoonTailTheme

/** Margen a los lados de todo el contenido de la pantalla. */
private val ScreenMargin = 16.dp

/** Alto mínimo de lo que se toca, como pide Material 3. */
private val MinTouchHeight = 48.dp

/**
 * Pantalla principal (V01): aviso de revisión, "Continúa leyendo" y el estante.
 *
 * Solo tiene la estructura. Faltan las portadas, los filtros, el cambio de vista
 * y el mini reproductor. Las pestañas Todo, Libros y Manga llegan con el manga
 * (decisión 3 de docs/interfaz-y-navegacion.md) y van sobre el estante.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    lastBookTitle: String?,
    onOpenBookClick: () -> Unit,
    onLastBookClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onReviewClick: () -> Unit,
    onSeriesClick: (seriesId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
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
        }
    ) { innerPadding ->
        // Todo se desplaza junto. innerPadding deja libre la barra superior y
        // las del sistema (la app se dibuja de borde a borde, ver MainActivity).
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = innerPadding) {
            item {
                OpenBookActions(
                    lastBookTitle = lastBookTitle,
                    onOpenBookClick = onOpenBookClick,
                    onLastBookClick = onLastBookClick
                )
            }
            if (state.pendingReviewCount > 0) {
                item { ReviewNotice(count = state.pendingReviewCount, onClick = onReviewClick) }
            }
            if (state.continueReading.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.main_continue_reading)) }
                item { ContinueReadingRow(state.continueReading) }
            }
            item { SectionTitle(stringResource(R.string.main_shelf)) }
            items(state.shelf, key = { series -> series.seriesId }) { series ->
                ShelfRow(series = series, onClick = { onSeriesClick(series.seriesId) })
            }
        }
    }
}

/**
 * Botones provisionales para probar el lector: elegir un EPUB a mano y volver al
 * último. Se quitan cuando los libros salgan de la biblioteca.
 */
@Composable
private fun OpenBookActions(
    lastBookTitle: String?,
    onOpenBookClick: () -> Unit,
    onLastBookClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (lastBookTitle != null) {
            Button(onClick = onLastBookClick, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.main_resume_book, lastBookTitle),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        OutlinedButton(onClick = onOpenBookClick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.main_open_book))
        }
    }
}

/** Aviso de que hay libros nuevos. Tocarlo abre la revisión. */
@Composable
private fun ReviewNotice(count: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
    ) {
        Row(
            modifier =
                Modifier.heightIn(
                    min = MinTouchHeight
                ).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                // El primer count elige singular o plural; el segundo es el
                // número que se escribe en el texto.
                text = pluralStringResource(R.plurals.main_review_notice, count, count),
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        // heading() deja que TalkBack salte de una sección a otra.
        modifier =
            Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Tarjetas de las series en curso. Se deslizan de lado. */
@Composable
private fun ContinueReadingRow(readingSeries: List<ReadingSeries>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(readingSeries, key = { series -> series.seriesId }) { series ->
            ReadingCard(series)
        }
    }
}

/** Serie en curso. Tocarla abrirá el lector cuando exista. */
@Composable
private fun ReadingCard(series: ReadingSeries) {
    Card(
        modifier = Modifier.width(240.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = series.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text =
                    stringResource(
                        R.string.main_volume_progress,
                        series.volumeNumber,
                        formatPercent(series.progress)
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Fila de una serie del estante. Tocar el nombre abre su ficha. */
@Composable
private fun ShelfRow(series: ShelfSeries, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = MinTouchHeight)
                .padding(horizontal = ScreenMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = series.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Escribe [fraction] (de 0 a 1) como lo hace cada idioma: "60 %" o "60%". */
@Composable
private fun formatPercent(fraction: Float): String {
    val locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getPercentInstance(locale).format(fraction)
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MainScreenPreview() {
    RaccoonTailTheme {
        MainScreen(
            state = sampleMainUiState(),
            lastBookTitle = "Libro de ejemplo",
            onOpenBookClick = {},
            onLastBookClick = {},
            onSearchClick = {},
            onSettingsClick = {},
            onReviewClick = {},
            onSeriesClick = {}
        )
    }
}
