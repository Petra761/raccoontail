package app.raccoontail.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.DisplayFont

/** Esquinas de una solapa: redondas solo por arriba. */
val TabShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)

/** Desde este tamaño de letra del sistema, las piezas se reparten en más líneas. */
const val LARGE_TEXT = 1.3f

private val TabTitleStyle =
    TextStyle(fontFamily = DisplayFont, fontSize = 17.sp, lineHeight = 24.sp)

/**
 * Hoja que sube desde abajo, con el título en una solapa como la de un archivador. Por dentro es
 * la de Material: trae hechos el gesto de cerrar, el botón de atrás y el foco de TalkBack.
 *
 * @param dimsBehind oscurece lo de detrás. En `false`, se ve tal cual mientras se cambia algo.
 * @param paperAlpha cuánto se ve el papel. En 0 la hoja se aparta y deja solo lo que siga dibujando
 *   [content], para ver lo de detrás.
 * @param action acción menor, en una solapa a la derecha.
 * @param picture lo que asoma por detrás del papel, a la derecha.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSheet(
    title: String,
    onDismiss: () -> Unit,
    dimsBehind: Boolean = true,
    paperAlpha: () -> Float = { 1f },
    action: (@Composable () -> Unit)? = null,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Con letra grande la hoja llena la pantalla: la solapa se queda debajo de la hora.
        modifier = Modifier.statusBarsPadding(),
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        ),
        shape = RectangleShape,
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onPaper,
        scrimColor = if (dimsBehind) BottomSheetDefaults.ScrimColor else Color.Transparent,
        dragHandle = null,
        // El papel llega hasta el borde de la pantalla y lo de dentro no.
        contentWindowInsets = { WindowInsets(0) }
    ) {
        TabSheetContent(title, action, paperAlpha, picture, content)
    }
}

@Composable
internal fun TabSheetContent(
    title: String,
    action: (@Composable () -> Unit)?,
    paperAlpha: () -> Float = { 1f },
    picture: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalBookColors.current
    // Con la letra grande no caben el título y la acción en la misma línea.
    val actionInside = LocalDensity.current.fontScale > LARGE_TEXT
    CompositionLocalProvider(LocalContentColor provides colors.onPaper) {
        Column {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = paperAlpha() }
                        .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = title,
                    style = TabTitleStyle,
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .tab(colors.paper, colors.mark)
                            .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 6.dp)
                            .semantics { heading() }
                )
                if (!actionInside) action?.invoke()
                picture?.invoke()
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .drawBehind { drawRect(colors.paper, alpha = paperAlpha()) }
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 18.dp)
            ) {
                if (actionInside && action != null) {
                    // Se aparta con el papel, igual que arriba.
                    Box(Modifier.graphicsLayer { alpha = paperAlpha() }) { action() }
                    Spacer(Modifier.height(12.dp))
                }
                content()
            }
        }
    }
}

/** Solapa de papel con el canto de arriba de [edge]. */
fun Modifier.tab(paper: Color, edge: Color): Modifier = clip(TabShape)
    .background(paper)
    .drawWithContent {
        drawContent()
        drawRect(edge, size = Size(size.width, 4.dp.toPx()))
    }

/** Acción en una solapa a la derecha del título, como "Restablecer texto". */
@Composable
fun TabAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalBookColors.current
    Text(
        text = text,
        style = LabelStyle,
        color = colors.onPaper,
        modifier =
            modifier
                .clip(TabShape)
                .background(colors.paperStrong)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp)
    )
}

@PiecePreviews
@Composable
private fun TabSheetPreview() = PiecePreview {
    TabSheetContent("Apariencia", action = { TabAction("Restablecer texto", onClick = {}) }) {
        ObiButton("Leer", onClick = {}, modifier = Modifier.fillMaxWidth())
    }
}
