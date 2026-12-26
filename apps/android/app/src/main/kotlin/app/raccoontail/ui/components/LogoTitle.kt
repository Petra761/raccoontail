package app.raccoontail.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.raccoontail.R

/** El logo con el nombre de la app, para la barra superior. */
@Composable
fun LogoTitle(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_logo_horizontal),
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier
    )
}
