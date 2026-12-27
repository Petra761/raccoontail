package app.raccoontail.volume

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.TabSheet
import app.raccoontail.design.obi
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.domain.ShelfFile
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.languageTitle

/** El lomo queda a la izquierda, con las esquinas menos redondas. */
private val BookShape =
    RoundedCornerShape(topStart = 3.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 3.dp)

/**
 * Qué archivo leer de un tomo que tiene varios (V09). El elegido se abre también la próxima vez.
 */
@Composable
fun ChooseFileSheet(
    dialog: VolumeDialog.ChooseFile,
    onRead: (ShelfFile) -> Unit,
    onDismiss: () -> Unit
) {
    val volume = dialog.volume
    BookTheme(rememberBookPalette(volume.spineColor, volume.accentColor)) {
        TabSheet(stringResource(R.string.choose_file_title), onDismiss) {
            FileChoices(dialog, onRead)
        }
    }
}

@Composable
internal fun FileChoices(dialog: VolumeDialog.ChooseFile, onRead: (ShelfFile) -> Unit) {
    var chosenId by rememberSaveable(dialog) { mutableLongStateOf(dialog.suggested.fileId) }
    val languages = dialog.files.map { it.language }
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        for (file in dialog.files) {
            // Con dos del mismo idioma, solo el nombre del archivo los distingue.
            val isOnly = languages.count { it == file.language } == 1
            FileCard(
                file = file,
                name = languageTitle(file.language).takeIf { isOnly } ?: file.fileName,
                selected = file.fileId == chosenId,
                onClick = { chosenId = file.fileId }
            )
        }
    }
    ObiButton(
        text = stringResource(R.string.choose_file_read),
        onClick = { onRead(dialog.files.first { it.fileId == chosenId }) },
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
    )
}

/** Un archivo como un libro cerrado, con las letras de su idioma en la tapa. */
@Composable
private fun FileCard(file: ShelfFile, name: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalBookColors.current
    Column(
        modifier =
            Modifier
                .width(144.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier =
                Modifier
                    .width(126.dp)
                    .clip(BookShape)
                    .background(colors.sheet)
                    .drawBehind {
                        drawRect(colors.line, size = Size(7.dp.toPx(), size.height))
                    }.border(1.dp, colors.line, BookShape),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.height(124.dp).padding(start = 7.dp),
                contentAlignment = Alignment.Center
            ) { LanguageLetters(file.language) }
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        // La faja abraza también el lomo.
                        .then(
                            if (selected) Modifier.obi(colors.main, colors.accent) else Modifier
                        ).heightIn(min = 44.dp)
                        .padding(start = 11.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name,
                    color = if (selected) colors.onMain else colors.onPaper,
                    style = LabelStyle.copy(fontSize = 15.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text =
                stringResource(
                    R.string.choose_file_detail,
                    file.fileName.substringAfterLast('.').uppercase(),
                    file.progression?.let { formatPercent(it) }
                        ?: stringResource(R.string.choose_file_not_started)
                ),
            color = colors.onPaperSoft,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** "ES". TalkBack ya lee el nombre del idioma. */
@Composable
private fun LanguageLetters(language: String?) {
    Text(
        text = language?.substringBefore('-')?.uppercase() ?: "?",
        // Fijo: es un dibujo de la tapa y con la letra grande no cabría.
        fontSize = with(LocalDensity.current) { 40.dp.toSp() },
        color = LocalBookColors.current.onPaper,
        fontFamily = DisplayFont,
        modifier = Modifier.clearAndSetSemantics {}
    )
}
