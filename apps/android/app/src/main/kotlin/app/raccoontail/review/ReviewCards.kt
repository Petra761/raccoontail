package app.raccoontail.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.kindName
import app.raccoontail.ui.languageName
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.volumeSummary

// Las cajas de la revisión (V11). La etiqueta de cada una dice qué encontró la app y qué le falta,
// y debajo resalta el botón más probable.

/**
 * Los libros nuevos de una serie.
 *
 * @param isLookingUp si ahora mismo se está preguntando a los catálogos.
 */
@Composable
internal fun GroupCard(
    group: ReviewEntry.SeriesGroup,
    box: ReviewBox?,
    isLookingUp: Boolean,
    onOpen: () -> Unit,
    onIdentify: () -> Unit,
    onApprove: () -> Unit
) {
    val needsChoice = group.books.any { it.needsChoice }
    val isWaiting = group.books.any { it.lookup == LookupState.WAITING }
    ReviewCard(
        box = box,
        books = { GroupBooks(group, box) },
        buttons = {
            val see =
                if (group.books.size == 1) R.string.review_see_book else R.string.review_see_volumes
            CardButton(stringResource(see), onOpen)
            when {
                needsChoice ->
                    CardButton(stringResource(R.string.review_choose), onIdentify, isMain = true)

                group.approvable.isEmpty() ->
                    CardButton(stringResource(R.string.review_identify), onIdentify, isMain = true)

                // Ninguno resalta: también se puede esperar.
                isWaiting -> {
                    CardButton(stringResource(R.string.review_identify), onIdentify)
                    CardButton(stringResource(R.string.review_approve_as_is), onApprove)
                }

                else -> CardButton(approveText(group), onApprove, isMain = true)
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
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun approveText(group: ReviewEntry.SeriesGroup): String {
    val count = group.approvable.size
    return if (count < group.books.size) {
        stringResource(R.string.review_approve_some, count)
    } else {
        stringResource(R.string.review_approve)
    }
}

@Composable
private fun GroupTexts(group: ReviewEntry.SeriesGroup, needsChoice: Boolean) {
    if (needsChoice) {
        CardTitle(stringResource(R.string.review_which))
        Text(group.title, style = MaterialTheme.typography.bodyMedium)
    } else {
        CardTitle(group.title)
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
    box: ReviewBox?,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
    onChoose: () -> Unit
) {
    val workTitle = entry.workTitle
    ReviewCard(
        box = box,
        books = { SeriesBooks(entry.covers, box) },
        buttons = {
            CardButton(stringResource(R.string.review_dismiss), onDismiss)
            if (workTitle != null) {
                CardButton(stringResource(R.string.review_accept), onAccept, isMain = true)
            } else {
                CardButton(stringResource(R.string.review_choose), onChoose, isMain = true)
            }
        }
    ) {
        CardTitle(
            if (workTitle != null) {
                stringResource(R.string.review_is_it, workTitle)
            } else {
                stringResource(R.string.review_which)
            }
        )
        if (workTitle == null) {
            Badge(
                pluralStringResource(R.plurals.review_options, entry.optionCount, entry.optionCount)
            )
        }
        SecondaryText(stringResource(R.string.review_suggestion_for, entry.seriesTitle))
    }
}

/** Un papelito que dice en qué punto está el libro. */
@Composable
private fun Badge(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(top = 4.dp)
                .clip(NotchedShape)
                .background(BadgeColor)
                .padding(start = 10.dp, top = 3.dp, end = 18.dp, bottom = 3.dp),
        style = LabelStyle.copy(fontSize = 13.sp, lineHeight = 18.sp)
    )
}

private val BadgeColor = Color(0xFFF6D784)

/** Un papel con la punta derecha cortada hacia dentro, como una cinta. */
private val NotchedShape: Shape =
    GenericShape { size, _ ->
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width - size.height * 0.3f, size.height / 2)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }

/** Otro archivo de un tomo que ya está en el estante. */
@Composable
internal fun SameVolumeCard(
    entry: ReviewEntry.SameVolume,
    box: ReviewBox?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onAdd: () -> Unit,
    onReplace: () -> Unit
) {
    ReviewCard(
        box = box,
        books = { SameVolumeBooks(entry, box) },
        isEnabled = enabled,
        corner = {
            // Por si la app se equivocó de tomo.
            IconButton(onClick = onEdit, enabled = enabled && box?.canBeTouched != false) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    modifier = Modifier.size(22.dp),
                    contentDescription = stringResource(R.string.review_edit, entry.book.fileName)
                )
            }
        },
        buttons = {
            // Mismo idioma: seguramente es una versión mejor. Otro idioma: se suma.
            CardButton(stringResource(R.string.review_add), onAdd, isMain = !entry.isSameLanguage)
            CardButton(
                stringResource(R.string.review_replace),
                onReplace,
                isMain = entry.isSameLanguage
            )
        }
    ) {
        CardTitle(sameVolumeTitle(entry))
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

/** El tomo está en el estante, pero su archivo no se encuentra y este puede ser otra edición. */
@Composable
internal fun MissingVolumeCard(
    entry: ReviewEntry.SameVolume,
    box: ReviewBox?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onUse: () -> Unit
) = ReviewCard(
    box = box,
    books = { SameVolumeBooks(entry, box) },
    isEnabled = enabled,
    buttons = {
        CardButton(stringResource(R.string.review_other_book), onEdit)
        CardButton(stringResource(R.string.review_use_this), onUse, isMain = true)
    }
) {
    CardTitle(sameVolumeTitle(entry))
    SecondaryText(stringResource(R.string.review_missing_volume))
    FileName(stringResource(R.string.review_missing_file, entry.current.fileName))
    FileName(stringResource(R.string.review_new_file, entry.book.fileName))
}

/** "El faro de las seis · tomo 4 · Español" */
@Composable
private fun sameVolumeTitle(entry: ReviewEntry.SameVolume): String {
    val volume =
        entry.book.volumeNumber?.let {
            stringResource(R.string.review_volume, formatVolume(it, currentLocale()))
        }
    return listOfNotNull(entry.seriesTitle, volume, languageTitle(entry.book.language))
        .joinToString(" · ")
}

/** Ignorar una copia no pide confirmación: se puede deshacer y recuperar. */
@Composable
internal fun CopyCard(entry: ReviewEntry.ExactCopy, box: ReviewBox?, onIgnore: () -> Unit) {
    ReviewCard(
        box = box,
        books = { CopyBooks(entry, box) },
        buttons = { CardButton(stringResource(R.string.review_ignore_copy), onIgnore) }
    ) {
        CardTitle(stringResource(R.string.review_exact_copy, entry.originalName))
        FileName(entry.book.fileName)
    }
}

@Composable
internal fun UnreadableCard(entry: ReviewEntry.Unreadable, box: ReviewBox?, onIgnore: () -> Unit) {
    val reason =
        when (entry.reason) {
            UnreadableReason.DRM -> R.string.review_drm
            UnreadableReason.DAMAGED -> R.string.review_damaged
        }
    ReviewCard(
        box = box,
        books = { UnreadableBook(entry, box) },
        isProblem = true,
        buttons = { CardButton(stringResource(R.string.review_ignore_file), onIgnore) }
    ) {
        CardTitle(stringResource(R.string.review_unreadable))
        SecondaryText(stringResource(reason))
        FileName(entry.book.fileName)
    }
}

/**
 * La forma común: los libros asoman de la caja, la etiqueta dice qué son y los botones van debajo.
 *
 * @param isProblem marca la etiqueta en rojo: la app no puede con ese libro.
 * @param corner lo que va en la esquina de la etiqueta.
 */
@Composable
private fun ReviewCard(
    box: ReviewBox?,
    books: @Composable BoxScope.() -> Unit,
    buttons: @Composable CardButtons.() -> Unit,
    isEnabled: Boolean = true,
    isProblem: Boolean = false,
    corner: (@Composable () -> Unit)? = null,
    texts: @Composable ColumnScope.() -> Unit
) {
    BookBoxWithButtons(
        books = books,
        lid = { box?.motion?.let { it.lid(it.elapsed.value) } ?: 0f },
        label = {
            val problem = MaterialTheme.colorScheme.error
            Row(
                if (isProblem) {
                    Modifier.drawBehind {
                        drawRect(problem, size = Size(6.dp.toPx(), size.height))
                    }
                } else {
                    Modifier
                }
            ) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(
                                start = if (isProblem) 20.dp else 14.dp,
                                top = 11.dp,
                                end = if (corner == null) 14.dp else 0.dp,
                                bottom = 12.dp
                            ),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    content = texts
                )
                corner?.invoke()
            }
        }
    ) {
        CardButtons(isEnabled && box?.canBeTouched != false).buttons()
    }
}

/** Los botones de una caja. No responden mientras se va. */
private class CardButtons(private val isEnabled: Boolean) {
    @Composable
    fun CardButton(text: String, onClick: () -> Unit, isMain: Boolean = false) {
        if (isMain) {
            ObiButton(text, onClick, isSmall = true, enabled = isEnabled)
        } else {
            PaperButton(text, onClick, isSmall = true, enabled = isEnabled)
        }
    }
}

@Composable
private fun CardTitle(text: String) = Text(text, style = WorkTitleStyle)

@Composable
private fun SecondaryText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
