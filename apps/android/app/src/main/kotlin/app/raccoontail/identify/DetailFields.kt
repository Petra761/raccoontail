package app.raccoontail.identify

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.CardRows
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperShape
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.obi
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.bookEdge
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.ClothCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.VolumeField

/** Los nombres de la obra, de los que se elige uno. El elegido lleva la faja. */
@Composable
internal fun NameOptions(titles: List<String>, chosen: String, onChoose: (String) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (title in titles) NameOption(title, title == chosen) { onChoose(title) }
    }
}

@Composable
private fun NameOption(title: String, isChosen: Boolean, onClick: () -> Unit) {
    val colors = LocalBookColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(PaperShape)
                .then(
                    if (isChosen) {
                        Modifier.obi(colors.main, colors.accent)
                    } else {
                        Modifier.background(colors.sheet).border(1.dp, colors.line, PaperShape)
                    }
                ).selectable(isChosen, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = if (isChosen) colors.onMain else colors.onPaper,
            style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp)
        )
        if (isChosen) {
            Icon(
                painter = painterResource(app.raccoontail.design.R.drawable.design_ic_check),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.onMain
            )
        }
    }
}

/** El tomo de cada libro. Con varios, cada uno en su repisa y con su portada. */
@Composable
internal fun VolumeFields(
    books: List<BookToIdentify>,
    covers: List<SubjectCover>,
    form: IdentifyForm,
    onChange: (IdentifyForm) -> Unit
) {
    val single = books.singleOrNull()
    if (single != null) {
        VolumeField(
            volume = form.volumes[single.id].orEmpty(),
            onChange = { onChange(form.withVolume(single.id, it)) },
            modifier = Modifier.padding(horizontal = ScreenMargin)
        )
        return
    }
    CardRows(
        options = books,
        modifier = Modifier.padding(horizontal = 11.dp),
        perRow = 2,
        perRowLarge = 1
    ) { book, itemModifier ->
        Column(itemModifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.padding(horizontal = 5.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(Modifier.clearAndSetSemantics {}.padding(bottom = 44.dp).width(104.dp)) {
                    val path = covers.find { it.id == book.id }?.path
                    if (path == null) {
                        ClothCover(title = null)
                    } else {
                        BookCover(path, Modifier.bookEdge())
                    }
                }
                VolumeField(
                    volume = form.volumes[book.id].orEmpty(),
                    onChange = { onChange(form.withVolume(book.id, it)) },
                    book = book.fileName
                )
            }
            ShelfBoard()
            FileName(
                name = book.fileName,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}
