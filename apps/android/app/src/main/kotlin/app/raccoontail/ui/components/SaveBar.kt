package app.raccoontail.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.ObiButton
import app.raccoontail.flight.appearsAfterBooks

/** El botón que guarda un formulario. El teclado no lo tapa: lo empuja hacia arriba. */
@Composable
internal fun SaveBar(enabled: Boolean, onSave: () -> Unit) {
    BottomBar(Modifier.appearsAfterBooks().imePadding()) {
        ObiButton(stringResource(R.string.edit_save), onSave, enabled = enabled)
    }
}

/**
 * El sitio de un formulario encima de [SaveBar]. Termina donde ella empieza a desvanecer lo que
 * tiene debajo: así, el campo en el que se escribe queda siempre a la vista.
 */
internal fun Modifier.formArea(innerPadding: PaddingValues): Modifier = padding(
    top = innerPadding.calculateTopPadding(),
    bottom = (innerPadding.calculateBottomPadding() - BottomBarFade).coerceAtLeast(0.dp)
).consumeWindowInsets(innerPadding)
