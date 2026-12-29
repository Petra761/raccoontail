package app.raccoontail.review

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperDialog
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.bookEdge
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.formatVolume
import app.raccoontail.flight.part
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.PaperSlip
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatPercent

/** Confirmar reemplazo (V13): dice qué cambia y qué no antes de hacerlo. */
@Composable
internal fun ReplaceDialog(
    entry: ReviewEntry.SameVolume,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) = BookTheme(palette = null) {
    val current = entry.current
    val number = entry.book.volumeNumber
    PaperDialog(
        title =
            if (number == null) {
                stringResource(R.string.replace_title_no_volume)
            } else {
                stringResource(R.string.replace_title, formatVolume(number, currentLocale()))
            },
        onDismiss = onDismiss,
        picture = { NewPushesOld(entry) },
        buttons = {
            ButtonRow {
                PaperButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    isSmall = true
                )
                ObiButton(
                    text = stringResource(R.string.review_replace),
                    onClick = onConfirm,
                    isSmall = true
                )
            }
        }
    ) {
        PaperSlip { FileName(stringResource(R.string.review_new_file, entry.book.fileName)) }
        PaperSlip(mark = LocalBookColors.current.line) {
            FileName(stringResource(R.string.review_current_file, current.fileName))
        }
        Text(stringResource(R.string.replace_old_file))
        current.progression?.let {
            Text(stringResource(R.string.replace_progress, formatPercent(it)))
        }
        if (current.bookmarkCount > 0) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.replace_bookmarks,
                        current.bookmarkCount,
                        current.bookmarkCount
                    ),
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private const val PUSH_MILLIS = 580
private val BookWidth = 74.dp

/** Se pasa un poco y vuelve. */
private val Tipping = CubicBezierEasing(0.4f, 0f, 0.4f, 1.4f)
private val Landing = CubicBezierEasing(0.3f, 0f, 0.4f, 1.2f)

/** El libro nuevo cae en la repisa y el que estaba se vence. Es un dibujo: TalkBack no lo lee. */
@Composable
private fun NewPushesOld(entry: ReviewEntry.SameVolume) {
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        elapsed.animateTo(PUSH_MILLIS.toFloat(), tween(PUSH_MILLIS, easing = LinearEasing))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(LocalBookColors.current.background)
            .clipToBounds()
            .padding(top = 18.dp)
            .clearAndSetSemantics {}
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                Modifier.width(BookWidth).graphicsLayer {
                    val landed = part(elapsed.value, 160f, 500f)
                    translationY = -90.dp.toPx() * (1 - Landing.transform(landed))
                    alpha = landed
                }
            ) {
                PendingCover(entry.book, Modifier.fillMaxWidth())
                CoverBand(
                    text = stringResource(R.string.review_new),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    isNew = true
                )
            }
            Box(
                Modifier.width(BookWidth).graphicsLayer {
                    val tipped = Tipping.transform(part(elapsed.value, 220f, 580f))
                    rotationZ = 12f * tipped
                    translationX = 4.dp.toPx() * tipped
                    translationY = 2.dp.toPx() * tipped
                    alpha = 1 - 0.25f * tipped.coerceIn(0f, 1f)
                    colorFilter = faded(tipped.coerceIn(0f, 1f))
                }
            ) {
                BookCover(
                    path = entry.volume.coverPath,
                    modifier = Modifier.fillMaxWidth().bookEdge(),
                    title = entry.seriesTitle
                )
                CoverBand(
                    text = stringResource(R.string.review_current),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    line = Color(0xFF8A8F9C)
                )
            }
        }
        ShelfBoard(isThick = true)
    }
}

/** Le quita color al libro que se va. */
private fun faded(amount: Float) =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1 - 0.65f * amount) })
