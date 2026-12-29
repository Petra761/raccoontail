package app.raccoontail.identify

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.raccoontail.R
import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperShape
import app.raccoontail.design.SlidingObi
import app.raccoontail.design.obi
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.ui.components.COVER_RATIO
import app.raccoontail.ui.components.CatalogCover

/** Lo que mide la portada que no se elige. */
private val OtherCoverWidth = 92.dp
private const val OTHER_SATURATION = 0.45f
private const val OTHER_ALPHA = 0.8f

private const val CHOOSE_MILLIS = 220

/**
 * La repisa de arriba: la portada que tienen los libros y la de la obra. Si hay que elegir, la
 * elegida se ve más grande y la otra, apagada.
 *
 * @param isSaved se ha guardado, y la portada elegida vuelve a su caja.
 */
@Composable
internal fun CoverStage(
    state: IdentifyDetailsState,
    entryId: Long,
    cover: CoverChoice?,
    onCover: (CoverChoice) -> Unit,
    isSaved: Boolean
) {
    val subject = state.subject
    val own = state.ownCovers.take(MOST_ON_STAGE)
    val work = state.details?.saved ?: state.chosen
    val fileId = subject?.covers?.firstOrNull()?.id
    val returnsWithCatalog = isSaved && cover == CoverChoice.CATALOG && fileId != null
    val catalogPlace =
        Modifier.fliesFromBefore(
            fileId = if (returnsWithCatalog) fileId else workPlace(entryId),
            index = own.size
        )

    if (state.hasCoverChoice && cover != null) {
        val name = stringResource(R.string.identify_cover)
        Stage(Modifier.selectableGroup().semantics { contentDescription = name }) {
            CoverOption(
                name = stringResource(R.string.identify_cover_file),
                isChosen = cover == CoverChoice.FILE,
                onClick = { onCover(CoverChoice.FILE) }
            ) { width ->
                // Si vuelve la otra, esta se queda.
                val covers = if (returnsWithCatalog) own.map { it.copy(id = NOT_FLYING) } else own
                BookStack(covers, subject?.title.orEmpty(), width, StageStep)
            }
            CoverOption(
                name = stringResource(R.string.identify_cover_catalog),
                isChosen = cover == CoverChoice.CATALOG,
                onClick = { onCover(CoverChoice.CATALOG) }
            ) { width ->
                WorkCover(work, isLoading = false, catalogPlace.width(width))
            }
        }
        return
    }
    Stage(Modifier.clearAndSetSemantics {}) {
        val showsOwn = own.isNotEmpty() || !state.showsCatalogCover
        if (showsOwn && subject != null) {
            StagePlace(Modifier.weight(1f)) {
                BookStack(
                    covers = own.ifEmpty { subject.covers.take(MOST_ON_STAGE) },
                    title = subject.title,
                    coverWidth = StageCoverWidth,
                    step = StageStep
                )
            }
        }
        if (state.showsCatalogCover) {
            StagePlace(Modifier.weight(1f)) {
                WorkCover(
                    saved = work,
                    isLoading = state.details == null,
                    modifier = catalogPlace.width(StageCoverWidth)
                )
            }
        }
    }
}

/** De aquí no sale ni llega ningún libro. */
private const val NOT_FLYING = 0L

/** La portada de la obra. Mientras se traen sus datos, una faja sube y baja por ella. */
@Composable
private fun WorkCover(saved: SavedWork?, isLoading: Boolean, modifier: Modifier) {
    val hasCover = saved != null && (saved.coverPath ?: saved.work.coverUrl) != null
    Box(modifier.aspectRatio(COVER_RATIO)) {
        if (saved != null && hasCover) CatalogCover(saved, Modifier.matchParentSize())
        if (isLoading) SlidingObi(Modifier.matchParentSize(), isOverPicture = hasCover)
    }
}

/** Una de las dos portadas, con su nombre debajo de la repisa. */
@Composable
private fun RowScope.CoverOption(
    name: String,
    isChosen: Boolean,
    onClick: () -> Unit,
    cover: @Composable (width: Dp) -> Unit
) {
    val animates = systemAnimationsEnabled()
    val chosen by
        animateFloatAsState(
            targetValue = if (isChosen) 1f else 0f,
            animationSpec = if (animates) tween(CHOOSE_MILLIS) else snap(),
            label = "portada elegida"
        )
    val colors = LocalBookColors.current
    Column(
        modifier =
            Modifier
                .weight(1f)
                // Ya se ve al crecer la portada: la mancha del toque cubriría también la repisa.
                .selectable(
                    selected = isChosen,
                    interactionSource = null,
                    indication = null,
                    role = Role.RadioButton,
                    onClick = onClick
                ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StagePlace {
            Box(
                Modifier.graphicsLayer {
                    val saturation = lerp(OTHER_SATURATION, 1f, chosen)
                    alpha = lerp(OTHER_ALPHA, 1f, chosen)
                    colorFilter =
                        if (chosen == 1f) {
                            null
                        } else {
                            ColorFilter.colorMatrix(
                                ColorMatrix().apply { setToSaturation(saturation) }
                            )
                        }
                }
            ) {
                cover(lerp(OtherCoverWidth, StageCoverWidth, chosen))
            }
        }
        Box(
            modifier =
                Modifier
                    .appearsAfterBooks()
                    // Deja sitio a la repisa, que va de lado a lado.
                    .padding(top = 27.dp)
                    .fillMaxWidth()
                    .clip(PaperShape)
                    .then(
                        if (isChosen) {
                            Modifier.obi(colors.main, colors.accent)
                        } else {
                            Modifier
                                .background(colors.sheet)
                                .border(1.dp, colors.line, PaperShape)
                        }
                    ).heightIn(min = 44.dp)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name,
                color = if (isChosen) colors.onMain else colors.onPaper,
                style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 20.sp),
                textAlign = TextAlign.Center
            )
        }
    }
}
