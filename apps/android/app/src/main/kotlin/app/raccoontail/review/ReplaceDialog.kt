package app.raccoontail.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatPercent

/** Confirmar reemplazo (V13): dice qué cambia y qué no antes de hacerlo. */
@Composable
internal fun ReplaceDialog(
    entry: ReviewEntry.SameVolume,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val current = entry.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            val number = entry.book.volumeNumber
            Text(
                if (number == null) {
                    stringResource(R.string.replace_title_no_volume)
                } else {
                    stringResource(R.string.replace_title, formatVolume(number, currentLocale()))
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FileName(stringResource(R.string.review_new_file, entry.book.fileName))
                FileName(stringResource(R.string.review_current_file, current.fileName))
                Text(stringResource(R.string.replace_old_file))
                current.progression?.let {
                    Text(stringResource(R.string.replace_progress, formatPercent(it)))
                }
                if (current.bookmarkCount > 0) {
                    Text(
                        pluralStringResource(
                            R.plurals.replace_bookmarks,
                            current.bookmarkCount,
                            current.bookmarkCount
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.review_replace)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
