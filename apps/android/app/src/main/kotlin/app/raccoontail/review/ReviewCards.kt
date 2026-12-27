package app.raccoontail.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.kindName
import app.raccoontail.ui.languageName
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.volumeSummary

// Las tarjetas de la revisión (V11). Cada una dice qué encontró la app y qué le falta, y
// resalta el botón más probable.

/**
 * Los libros nuevos de una serie.
 *
 * @param isLookingUp si ahora mismo se está preguntando a los catálogos.
 */
@Composable
internal fun GroupCard(
    group: ReviewEntry.SeriesGroup,
    isLookingUp: Boolean,
    onOpen: () -> Unit,
    onIdentify: () -> Unit,
    onApprove: () -> Unit
) {
    val needsChoice = group.books.any { it.needsChoice }
    val isWaiting = group.books.any { it.lookup == LookupState.WAITING }
    ReviewCard(
        image = {
            BookCover(
                group.books.firstNotNullOfOrNull { it.coverPath },
                Modifier.width(SmallCoverWidth)
            )
        },
        buttons = {
            OutlinedButton(onClick = onOpen) {
                Text(
                    stringResource(
                        if (group.books.size == 1) {
                            R.string.review_see_book
                        } else {
                            R.string.review_see_volumes
                        }
                    )
                )
            }
            when {
                needsChoice ->
                    Button(onClick = onIdentify) { Text(stringResource(R.string.review_choose)) }

                group.approvable.isEmpty() ->
                    Button(onClick = onIdentify) { Text(stringResource(R.string.review_identify)) }

                // Ninguno resalta: también se puede esperar.
                isWaiting -> {
                    OutlinedButton(onClick = onIdentify) {
                        Text(stringResource(R.string.review_identify))
                    }
                    OutlinedButton(onClick = onApprove) {
                        Text(stringResource(R.string.review_approve_as_is))
                    }
                }

                else -> ApproveButton(group, onApprove)
            }
        }
    ) {
        GroupTexts(group, needsChoice)
        when {
            needsChoice -> {
                val count = group.books.maxOf { it.optionCount }
                Badge(pluralStringResource(R.plurals.review_options, count, count))
            }

            isWaiting ->
                Badge(
                    stringResource(
                        if (isLookingUp) R.string.review_looking_up else R.string.review_waiting
                    )
                )

            group.books.any { it.lookup == LookupState.FAILED } ->
                SecondaryText(stringResource(R.string.review_lookup_failed))
        }
        val doubtful = group.books.count { it.needsCheck }
        if (doubtful > 0) {
            Text(
                text = pluralStringResource(R.plurals.review_to_check, doubtful, doubtful),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun ApproveButton(group: ReviewEntry.SeriesGroup, onApprove: () -> Unit) {
    val count = group.approvable.size
    Button(onClick = onApprove) {
        Text(
            if (count < group.books.size) {
                stringResource(R.string.review_approve_some, count)
            } else {
                stringResource(R.string.review_approve)
            }
        )
    }
}

@Composable
private fun GroupTexts(group: ReviewEntry.SeriesGroup, needsChoice: Boolean) {
    if (needsChoice) {
        Text(
            text = stringResource(R.string.review_which),
            style = MaterialTheme.typography.titleMedium
        )
        SecondaryText(group.title)
    } else {
        Text(group.title, style = MaterialTheme.typography.titleMedium)
        group.books.firstNotNullOfOrNull { it.secondTitle }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
    }
    val kind = kindName(group.books.first().kind)
    val volumes = volumeSummary(group.books.map { it.volumeNumber })
    SecondaryText(listOfNotNull(kind, volumes).joinToString(" · "))
    val single = group.books.singleOrNull()
    if (single != null) {
        FileName(single.fileName)
    } else {
        SecondaryText(
            pluralStringResource(R.plurals.review_files, group.books.size, group.books.size)
        )
    }
}

/** Lo que encontró el catálogo para una serie que ya está en el estante. */
@Composable
internal fun SuggestionCard(
    entry: ReviewEntry.Suggestion,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onChoose: () -> Unit
) {
    val workTitle = entry.workTitle
    ReviewCard(
        image = {},
        buttons = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.review_dismiss))
            }
            if (workTitle != null) {
                Button(onClick = onAccept) { Text(stringResource(R.string.review_accept)) }
            } else {
                Button(onClick = onChoose) { Text(stringResource(R.string.review_choose)) }
            }
        }
    ) {
        Text(
            text =
                if (workTitle != null) {
                    stringResource(R.string.review_is_it, workTitle)
                } else {
                    stringResource(R.string.review_which)
                },
            style = MaterialTheme.typography.titleMedium
        )
        if (workTitle == null) {
            Badge(
                pluralStringResource(R.plurals.review_options, entry.optionCount, entry.optionCount)
            )
        }
        SecondaryText(stringResource(R.string.review_suggestion_for, entry.seriesTitle))
    }
}

/** Una nota corta que dice en qué punto está la tarjeta. */
@Composable
private fun Badge(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelLarge
        )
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
        image = { BookCover(entry.book.coverPath, Modifier.width(SmallCoverWidth)) },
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
        image = { BookCover(entry.book.coverPath, Modifier.width(SmallCoverWidth)) },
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
