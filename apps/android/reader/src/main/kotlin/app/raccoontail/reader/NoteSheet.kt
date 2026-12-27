package app.raccoontail.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.raccoontail.design.LinkButton
import app.raccoontail.design.TabAction
import app.raccoontail.design.TabSheet

/** Nota del libro en una hoja, para leerla sin salir de la página. */
@Composable
internal fun NoteSheet(note: BookNote, onGoToNote: () -> Unit, onClose: () -> Unit) {
    TabSheet(
        title = stringResource(R.string.reader_note),
        onDismiss = onClose,
        action = { TabAction(stringResource(R.string.reader_close), onClick = onClose) }
    ) {
        Text(text = note.text, style = MaterialTheme.typography.bodyLarge)
        // Salida por si lo reconocido como nota era en realidad otro enlace.
        LinkButton(stringResource(R.string.reader_note_go), onClick = onGoToNote)
    }
}
