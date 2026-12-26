package app.raccoontail.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.domain.MatchSource
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SearchMatch
import app.raccoontail.domain.SeriesResult
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.VolumeResult
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.isMissing
import app.raccoontail.shelf.seriesProgress
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.volumeName

/** Una serie encontrada. Tocarla abre su ficha. */
@Composable
internal fun SeriesResultRow(result: SeriesResult, onClick: () -> Unit) {
    ResultRow(
        coverPath = result.series.currentVolume.coverPath,
        title = result.series.title,
        match = result.match,
        detail = seriesProgress(result.series),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Un tomo encontrado. Tocarlo lo abre y mantenerlo pulsado muestra su menú. */
@Composable
internal fun VolumeResultRow(result: VolumeResult, onClick: () -> Unit, onMenu: () -> Unit) {
    val options = stringResource(R.string.volume_options)
    ResultRow(
        coverPath = result.volume.coverPath,
        title = result.series.title,
        match = result.match,
        detail = volumeState(result.volume),
        modifier =
            Modifier
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = options,
                    onLongClick = onMenu,
                    onClick = onClick
                ).semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(options) {
                                onMenu()
                                true
                            }
                        )
                }
    )
}

@Composable
private fun ResultRow(
    coverPath: String?,
    title: String,
    match: SearchMatch?,
    detail: String,
    modifier: Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(modifier)
                .padding(horizontal = ScreenMargin, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(coverPath, Modifier.width(SmallCoverWidth))
        Column(Modifier.weight(1f)) {
            Text(
                text =
                    if (match?.source == MatchSource.MAIN_TITLE) {
                        highlighted(match)
                    } else {
                        AnnotatedString(title)
                    },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // Sin esto no se entendería por qué sale una serie que se llama de otra forma.
            when (match?.source) {
                MatchSource.OTHER_TITLE -> Detail(highlighted(match, R.string.search_match_title))
                MatchSource.FILE_NAME -> Detail(highlighted(match, R.string.search_match_file))
                else -> Unit
            }
            Detail(AnnotatedString(detail))
        }
        trailing()
    }
}

@Composable
private fun Detail(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** El texto de [match] con lo buscado resaltado, dentro de la frase [sentence] si se da una. */
@Composable
private fun highlighted(match: SearchMatch, sentence: Int? = null): AnnotatedString {
    val text = if (sentence == null) match.text else stringResource(sentence, match.text)
    val offset = text.indexOf(match.text)
    val style =
        SpanStyle(
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            fontWeight = FontWeight.Bold,
            background = MaterialTheme.colorScheme.tertiaryContainer
        )
    return buildAnnotatedString {
        append(text)
        for (range in match.ranges) {
            addStyle(style, offset + range.first, offset + range.last + 1)
        }
    }
}

/** "Tomo 2 · Leyendo · 60 %". */
@Composable
private fun volumeState(volume: ShelfVolume): String = listOfNotNull(
    volumeName(volume.number, withoutNumber = "").ifEmpty { null },
    statusName(volume.status),
    volume.progression
        ?.takeIf { volume.status == ReadingStatus.READING }
        ?.let { formatPercent(it) },
    if (volume.isMissing) stringResource(R.string.series_missing_file) else null
).joinToString(" · ")
