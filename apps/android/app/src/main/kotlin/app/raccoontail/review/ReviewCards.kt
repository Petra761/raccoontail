package app.raccoontail.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatVolume
import app.raccoontail.ui.kindName
import app.raccoontail.ui.languageName
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.volumeSummary

// Las tarjetas de la revisión (V11). Cada una dice qué encontró la app y qué le falta, y
// resalta el botón más probable.

/** Los libros nuevos de una serie. */
@Composable
internal fun GroupCard(
    group: ReviewEntry.SeriesGroup,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onApprove: () -> Unit
) {
    val single = group.books.singleOrNull()
    val doubtful = group.books.count { it.needsCheck }
    ReviewCard(
        image = { BookCover(group.books.firstNotNullOfOrNull { it.coverPath }) },
        buttons = {
            val ready = group.ready.size
            OutlinedButton(onClick = onOpen) {
                Text(
                    stringResource(
                        if (single ==
                            null
                        ) {
                            R.string.review_see_volumes
                        } else {
                            R.string.review_see_book
                        }
                    )
                )
            }
            when {
                ready == 0 ->
                    Button(onClick = onEdit) { Text(stringResource(R.string.review_complete)) }

                ready < group.books.size ->
                    Button(onClick = onApprove) {
                        Text(stringResource(R.string.review_approve_some, ready))
                    }

                else ->
                    Button(onClick = onApprove) { Text(stringResource(R.string.review_approve)) }
            }
        }
    ) {
        Text(group.title, style = MaterialTheme.typography.titleMedium)
        val kind = kindName(group.books.first().kind)
        val volumes = volumeSummary(group.books.map { it.volumeNumber })
        SecondaryText(listOfNotNull(kind, volumes).joinToString(" · "))
        if (single != null) {
            FileName(single.fileName)
        } else {
            SecondaryText(
                pluralStringResource(R.plurals.review_files, group.books.size, group.books.size)
            )
        }
        if (doubtful > 0) {
            Text(
                text = pluralStringResource(R.plurals.review_to_check, doubtful, doubtful),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

/** Otro archivo de un tomo que ya está en el estante. */
@Composable
internal fun SameVolumeCard(
    entry: ReviewEntry.SameVolume,
    enabled: Boolean,
    onEdit: () -> Unit,
    onAdd: () -> Unit,
    onReplace: () -> Unit
) {
    val number = entry.book.volumeNumber
    ReviewCard(
        image = { BookCover(entry.book.coverPath) },
        corner = {
            // Por si la app se equivocó de tomo.
            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.review_edit, entry.book.fileName)
                )
            }
        },
        buttons = {
            // Mismo idioma: seguramente es una versión mejor. Otro idioma: se suma.
            MaybeMainButton(
                text = stringResource(R.string.review_add),
                isMain = !entry.isSameLanguage,
                enabled = enabled,
                onClick = onAdd
            )
            MaybeMainButton(
                text = stringResource(R.string.review_replace),
                isMain = entry.isSameLanguage,
                enabled = enabled,
                onClick = onReplace
            )
        }
    ) {
        val volume =
            number?.let {
                stringResource(R.string.review_volume, formatVolume(it, currentLocale()))
            }
        Text(
            text =
                listOfNotNull(entry.seriesTitle, volume, languageTitle(entry.book.language))
                    .joinToString(" · "),
            style = MaterialTheme.typography.titleMedium
        )
        val currentLanguage = languageName(entry.current.language)
        SecondaryText(
            if (currentLanguage == null) {
                stringResource(R.string.review_same_volume)
            } else {
                stringResource(R.string.review_same_volume_in, currentLanguage)
            }
        )
        FileName(stringResource(R.string.review_current_file, entry.current.fileName))
        FileName(stringResource(R.string.review_new_file, entry.book.fileName))
    }
}

@Composable
private fun MaybeMainButton(text: String, isMain: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (isMain) {
        Button(onClick = onClick, enabled = enabled) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled) { Text(text) }
    }
}

/** Ignorar una copia no pide confirmación: se puede deshacer y recuperar. */
@Composable
internal fun CopyCard(entry: ReviewEntry.ExactCopy, onIgnore: () -> Unit) {
    ReviewCard(
        image = { BookCover(entry.book.coverPath) },
        buttons = {
            OutlinedButton(onClick = onIgnore) {
                Text(stringResource(R.string.review_ignore_copy))
            }
        }
    ) {
        Text(
            text = stringResource(R.string.review_exact_copy, entry.originalName),
            style = MaterialTheme.typography.titleMedium
        )
        FileName(entry.book.fileName)
    }
}

@Composable
internal fun UnreadableCard(entry: ReviewEntry.Unreadable, onIgnore: () -> Unit) {
    val (icon, reason) =
        when (entry.reason) {
            UnreadableReason.DRM -> R.drawable.ic_lock to R.string.review_drm
            UnreadableReason.DAMAGED -> R.drawable.ic_error to R.string.review_damaged
        }
    ReviewCard(
        image = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        borderColor = MaterialTheme.colorScheme.error,
        buttons = {
            OutlinedButton(onClick = onIgnore) {
                Text(stringResource(R.string.review_ignore_file))
            }
        }
    ) {
        Text(
            text = stringResource(R.string.review_unreadable),
            style = MaterialTheme.typography.titleMedium
        )
        SecondaryText(stringResource(reason))
        FileName(entry.book.fileName)
    }
}

/** La forma común: imagen a la izquierda, textos al lado y botones abajo a la derecha. */
@Composable
private fun ReviewCard(
    image: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    borderColor: Color? = null,
    corner: @Composable () -> Unit = {},
    texts: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                image()
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = texts
                )
                corner()
            }
            // FlowRow: con letra grande, los botones pasan a otra línea en vez de cortarse.
            FlowRow(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                buttons()
            }
        }
    }
}

@Composable
private fun SecondaryText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
