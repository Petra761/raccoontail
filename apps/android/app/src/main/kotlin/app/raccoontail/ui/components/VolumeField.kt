package app.raccoontail.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import app.raccoontail.R
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.isValidVolume
import app.raccoontail.ui.moveVolume

/**
 * El tomo de un libro. Se corrige con dos toques o escribiéndolo, por los tomos intermedios
 * como el 4.5.
 */
@Composable
fun VolumeField(volume: String, onChange: (String) -> Unit) {
    val locale = currentLocale()
    val isValid = isValidVolume(volume)
    OutlinedTextField(
        value = volume,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
        label = { Text(stringResource(R.string.edit_volume)) },
        leadingIcon = {
            IconButton(onClick = { onChange(moveVolume(volume, -1, locale)) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = stringResource(R.string.edit_volume_previous)
                )
            }
        },
        trailingIcon = {
            IconButton(onClick = { onChange(moveVolume(volume, 1, locale)) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.edit_volume_next)
                )
            }
        },
        supportingText = {
            Text(
                stringResource(
                    if (isValid) R.string.edit_volume_help else R.string.edit_volume_wrong
                )
            )
        },
        isError = !isValid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}
