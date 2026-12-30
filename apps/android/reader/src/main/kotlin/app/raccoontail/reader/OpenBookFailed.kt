package app.raccoontail.reader

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.raccoontail.data.book.OpenBookError
import app.raccoontail.design.COVER_RATIO
import app.raccoontail.design.ClothCover
import app.raccoontail.design.Danger
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.emptySpot
import app.raccoontail.design.obi
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.RaccoonTailTheme

private val BookWidth = 138.dp
private val Landing = CubicBezierEasing(0.3f, 1.2f, 0.5f, 1f)

/**
 * Un libro que no se abre, en su tabla: falta si no está el archivo, está roto si se dañó
 * y lleva candado si está protegido.
 */
@Composable
internal fun OpenBookFailed(error: OpenBookError, onBack: () -> Unit) {
    val message =
        when (error) {
            OpenBookError.UNREADABLE -> R.string.reader_error_unreadable
            OpenBookError.UNSUPPORTED -> R.string.reader_error_unsupported
            OpenBookError.PROTECTED -> R.string.reader_error_protected
        }
    val animates = systemAnimationsEnabled()
    val landed = remember { Animatable(if (animates) 0f else 1f) }
    LaunchedEffect(Unit) { landed.animateTo(1f, tween(300, easing = Landing)) }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .width(BookWidth)
                .graphicsLayer {
                    translationY = -26.dp.toPx() * (1 - landed.value)
                    alpha = landed.value.coerceIn(0f, 1f)
                }
        ) {
            when (error) {
                OpenBookError.UNREADABLE -> MissingBook()

                OpenBookError.UNSUPPORTED ->
                    BandedBook(R.drawable.reader_ic_bad_file, isTorn = true)

                OpenBookError.PROTECTED -> BandedBook(R.drawable.reader_ic_lock)
            }
        }
        ShelfBoard()
        Text(
            text = stringResource(message),
            modifier = Modifier.padding(start = 24.dp, top = 22.dp, end = 24.dp),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        ObiButton(
            text = stringResource(R.string.reader_back),
            onClick = onBack,
            modifier =
                Modifier
                    .padding(start = 24.dp, top = 22.dp, end = 24.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
        )
    }
}

@Composable
private fun MissingBook() {
    val outline = LocalBookColors.current.onBackgroundSoft
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(COVER_RATIO).emptySpot(outline, 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.reader_ic_bad_file),
            contentDescription = null,
            modifier = Modifier.size(52.dp),
            tint = MaterialTheme.colorScheme.error
        )
    }
}

/** Un libro con la faja roja de los avisos y un icono que dice qué le pasa. */
@Composable
private fun BandedBook(icon: Int, isTorn: Boolean = false) {
    val shape = if (isTorn) Modifier.clip(TornShape) else Modifier
    ClothCover(title = null, modifier = shape.fillMaxWidth())
    Box(
        modifier =
            Modifier
                .padding(top = 34.dp)
                .fillMaxWidth()
                .height(52.dp)
                .obi(Danger, Color.White.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = Color.White)
    }
}

/** Con la esquina de abajo a la derecha arrancada, por debajo de la faja. */
private val TornShape: Shape =
    GenericShape { size, _ ->
        val corners =
            listOf(
                1f to 0f, 1f to 0.46f, 0.84f to 0.51f, 0.92f to 0.57f, 0.7f to 0.61f,
                0.78f to 0.68f, 0.52f to 0.71f, 0.6f to 0.79f, 0.34f to 0.82f, 0.42f to 0.9f,
                0.2f to 0.92f, 0f to 1f
            )
        moveTo(0f, 0f)
        corners.forEach { (x, y) -> lineTo(x * size.width, y * size.height) }
        close()
    }

private class PreviewErrors : PreviewParameterProvider<OpenBookError> {
    override val values = OpenBookError.entries.asSequence()
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun OpenBookFailedPreview(@PreviewParameter(PreviewErrors::class) error: OpenBookError) {
    RaccoonTailTheme {
        Surface(color = LocalBookColors.current.background) { OpenBookFailed(error, onBack = {}) }
    }
}
