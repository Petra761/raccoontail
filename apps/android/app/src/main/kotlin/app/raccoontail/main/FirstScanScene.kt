package app.raccoontail.main

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.raccoontail.R
import app.raccoontail.backup.BackupWork
import app.raccoontail.backup.UseBackupButton
import app.raccoontail.design.AnimatedLogo
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LightPaper
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.obi
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.shelf.ScreenMargin

private val SpotHeights =
    listOf(105, 118, 95, 113, 100, 120, 90, 110, 115, 97, 108, 92, 118, 102)
internal val SpotColors =
    listOf(
        Color(0xFF3A68A4),
        Color(0xFFB8436A),
        Color(0xFF23756D),
        Color(0xFFC98A2B),
        Color(0xFF69499A),
        Color(0xFFA8512F),
        Color(0xFF8A6415)
    )
internal val SpotCount = SpotHeights.size

private val SpotsHeight = 124.dp
private val SpotsWidth = 460.dp
private val FolderWidth = 196.dp
private val FolderHeight = 150.dp

/** De dónde salen los libros: lo alto de la carpeta, visto desde el primer hueco. */
private val BooksOrigin = Offset(125f, 189f)

/** Las veces que TalkBack dice por dónde va la revisión. */
private const val ANNOUNCEMENTS = 4

private val Landing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)
private val Sliding = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)
private val Flying = CubicBezierEasing(0.4f, 0.1f, 0.4f, 1f)

/** Cuántos de los [spots] huecos de la repisa están llenos. */
internal fun filledSpots(done: Int, total: Int, spots: Int): Int =
    if (total == 0) 0 else (done.toLong() * spots / total).toInt().coerceIn(0, spots)

/** Dónde está cada libro de la repisa, dentro de [area]. */
internal fun spotRect(index: Int, area: Rect, density: Float): Rect {
    val gap = 3 * density
    val side = 6 * density
    val width = (area.width - side * 2 - gap * (SpotCount - 1)) / SpotCount
    val height = SpotHeights[index] * density
    val left = area.left + side + index * (width + gap)
    return Rect(left, area.bottom - height, left + width, area.bottom)
}

internal fun spotColor(index: Int) = SpotColors[index * 3 % SpotColors.size]

/** Un libro de pie visto por el lomo. */
internal fun DrawScope.drawSpine(place: Rect, color: Color, alpha: Float = 1f) {
    val shade = 2.dp.toPx()
    val edge = Size(shade, place.height)
    drawRoundRect(color, place.topLeft, place.size, CornerRadius(shade), alpha = alpha)
    drawRect(Color.White.copy(alpha = 0.22f * alpha), place.topLeft, edge)
    drawRect(
        Color.Black.copy(alpha = 0.2f * alpha),
        Offset(place.right - shade, place.top),
        edge
    )
}

private enum class Step { CHOOSE, SCAN, NOTHING }

private val MainContent.step: Step?
    get() = when (this) {
        is MainContent.NoFolders -> Step.CHOOSE
        is MainContent.FirstScan -> Step.SCAN
        is MainContent.NoBooks -> Step.NOTHING
        is MainContent.Loading, is MainContent.Library -> null
    }

/** Cómo pasa la escena de un paso a otro. */
private class SceneMotion(first: Step) {
    var shown by mutableStateOf(first)
        private set

    /** La carpeta cayendo en la tabla y los textos apareciendo, de 0 a 1. */
    val entered = Animatable(1f)

    /** La carpeta, en el centro (0) o a la izquierda, dejando sitio al logo (1). */
    val aside = Animatable(if (first == Step.SCAN) 1f else 0f)

    private var counted: MainContent.FirstScan? = null

    val isFolderAside get() = shown == Step.SCAN && aside.value == 1f

    /**
     * Al terminar llega un momento sin cifras, mientras se guardan los libros: se sigue con la
     * última cuenta de esa carpeta, para que la repisa no se vacíe de golpe.
     */
    fun withLastCount(scan: MainContent.FirstScan): MainContent.FirstScan {
        if (scan.total > 0 || counted?.folderName != scan.folderName) counted = scan
        return counted ?: scan
    }

    suspend fun goTo(step: Step, animates: Boolean) {
        if (step == shown) return
        val wasScanning = shown == Step.SCAN
        entered.snapTo(if (animates) 0f else 1f)
        shown = step
        val target = if (step == Step.SCAN) 1f else 0f
        if (!animates) {
            aside.snapTo(target)
        } else if (wasScanning) {
            aside.animateTo(target, tween(360, easing = Sliding))
            entered.animateTo(1f, tween(240))
        } else {
            entered.animateTo(1f, tween(300, easing = LinearEasing))
            aside.animateTo(target, tween(400, easing = Sliding))
        }
    }
}

/**
 * Primera vez (V02 a V04): una repisa vacía y, debajo, la carpeta de los libros. Al revisarla,
 * los libros salen de ella y llenan la repisa, que hace de barra de progreso.
 *
 * @param farewell se queda con la repisa, para despedirla cuando la escena se vaya.
 */
@Composable
internal fun FirstScanScene(
    content: MainContent,
    onChooseFolder: () -> Unit,
    onUseBackup: () -> Unit,
    modifier: Modifier = Modifier,
    backupWork: BackupWork? = null,
    farewell: ScanFarewell = remember { ScanFarewell() }
) {
    val step = content.step ?: return
    val animates = systemAnimationsEnabled()
    val motion = remember { SceneMotion(step) }
    LaunchedEffect(step) { motion.goTo(step, animates) }
    // En el primer cuadro el movimiento aún no ha empezado.
    val entered = { if (animates && motion.shown != step) 0f else motion.entered.value }

    val isLarge = LocalDensity.current.fontScale >= LARGE_TEXT
    // Con letra grande, la repisa vacía dejaría el botón fuera de la pantalla.
    val showsSpots = step == Step.SCAN || !isLarge
    val scan = (content as? MainContent.FirstScan)?.let(motion::withLastCount)
    // Hasta que la carpeta no está en su sitio, no sale ningún libro de ella.
    val isOpen by remember { derivedStateOf { motion.isFolderAside } }
    val filled = if (scan == null || !isOpen) 0 else filledSpots(scan.done, scan.total, SpotCount)
    SideEffect { farewell.books = filled }
    Column(modifier.fillMaxWidth().padding(top = if (isLarge) 0.dp else 56.dp, bottom = 24.dp)) {
        Column(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = SpotsWidth)
                .padding(start = ScreenMargin, top = 18.dp, end = ScreenMargin)
        ) {
            if (showsSpots) {
                BookSpots(
                    filled = filled,
                    isSearching = scan != null && scan.total == 0,
                    modifier = Modifier.onPlaced { farewell.spots = it.boundsInRoot() }
                )
                ShelfBoard()
            }
            Floor(
                folder = FolderInScene(step, content.folderName, turn = filled),
                entered = entered,
                aside = { motion.aside.value },
                modifier = Modifier.height(if (showsSpots) 196.dp else 158.dp)
            )
        }
        ShelfBoard()
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 22.dp)
                    .graphicsLayer { alpha = entered().coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SceneTexts(content)
            if (step != Step.SCAN) {
                ObiButton(
                    text =
                        stringResource(
                            if (step == Step.CHOOSE) {
                                R.string.main_choose_folder
                            } else {
                                R.string.main_choose_other_folder
                            }
                        ),
                    onClick = onChooseFolder,
                    modifier = Modifier.padding(
                        top = 22.dp
                    ).widthIn(max = SpotsWidth).fillMaxWidth()
                )
            }
            if (step == Step.CHOOSE) {
                UseBackupButton(
                    text = stringResource(R.string.main_have_backup),
                    work = backupWork,
                    onClick = onUseBackup,
                    modifier = Modifier.padding(top = 10.dp).widthIn(max = SpotsWidth)
                )
            }
        }
        if (scan != null && scan.total > 0) ScanCount(scan)
    }
}

private val MainContent.folderName: String?
    get() = when (this) {
        is MainContent.FirstScan -> folderName
        is MainContent.NoBooks -> folderName
        else -> null
    }

@Composable
private fun SceneTexts(content: MainContent) {
    val title =
        when (content) {
            is MainContent.FirstScan ->
                stringResource(R.string.main_first_scan_title, content.folderName)

            is MainContent.NoBooks ->
                if (content.folderName == null) {
                    stringResource(R.string.main_no_books_title_several)
                } else {
                    stringResource(R.string.main_no_books_title, content.folderName)
                }

            else -> stringResource(R.string.main_no_folders_title)
        }
    val message =
        when (content) {
            is MainContent.FirstScan -> R.string.main_first_scan
            is MainContent.NoBooks -> R.string.main_no_books
            else -> R.string.main_no_folders
        }
    Text(
        text = title,
        modifier = Modifier.semantics { heading() },
        style = SectionStyle.copy(fontSize = 20.sp, lineHeight = 27.sp),
        textAlign = TextAlign.Center
    )
    Text(
        text = stringResource(message),
        modifier = Modifier.padding(top = 8.dp),
        color = LocalBookColors.current.onBackgroundSoft,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
    )
}

/** "40 de 124 libros", en una faja de lado a lado. */
@Composable
private fun ScanCount(scan: MainContent.FirstScan) {
    val colors = LocalBookColors.current
    val text =
        pluralStringResource(R.plurals.main_first_scan_count, scan.total, scan.done, scan.total)
    // TalkBack no lo dice con cada libro: solo al cambiar de cuarto.
    val quarter = filledSpots(scan.done, scan.total, ANNOUNCEMENTS)
    val announced = remember(quarter, scan.total) { text }
    Box(
        Modifier.size(1.dp).clearAndSetSemantics {
            contentDescription = announced
            liveRegion = LiveRegionMode.Polite
        }
    )
    Text(
        text = text,
        modifier =
            Modifier
                .padding(top = 19.dp)
                .fillMaxWidth()
                .obi(colors.paper, colors.mark)
                .padding(horizontal = 16.dp, vertical = 13.dp),
        color = colors.onPaper,
        style = SectionStyle.copy(fontSize = 17.sp, lineHeight = 24.sp),
        textAlign = TextAlign.Center
    )
}

/**
 * Los huecos de la repisa. Los libros llegan volando desde la carpeta, que está debajo.
 *
 * @param isSearching aún no se sabe cuántos libros hay: los huecos laten.
 */
@Composable
private fun BookSpots(filled: Int, isSearching: Boolean, modifier: Modifier) {
    val animates = systemAnimationsEnabled()
    val outline = LocalBookColors.current.onBackgroundSoft
    val arrived =
        List(SpotCount) { index ->
            animateFloatAsState(
                targetValue = if (index < filled) 1f else 0f,
                animationSpec =
                    if (animates && index < filled) tween(420, easing = Flying) else snap(),
                label = "libro"
            )
        }
    val beats = if (isSearching && animates) spotBeats() else null
    Canvas(
        modifier
            // Los libros pasan por delante de la carpeta.
            .graphicsLayer {}
            .fillMaxWidth()
            .height(SpotsHeight)
    ) {
        val area = Rect(Offset.Zero, size)
        repeat(SpotCount) { index ->
            val place = spotRect(index, area, density)
            if (arrived[index].value < 1f) {
                drawSpot(place, outline, alpha = beats?.get(index)?.value ?: 0.75f)
            }
        }
        repeat(SpotCount) { index ->
            val progress = arrived[index].value
            if (progress > 0f) {
                drawArriving(spotRect(index, area, density), spotColor(index), progress)
            }
        }
    }
}

@Composable
private fun spotBeats(): List<State<Float>> {
    val transition = rememberInfiniteTransition(label = "huecos")
    return List(SpotCount) { index ->
        transition.animateFloat(
            initialValue = 0.75f,
            targetValue = 0.25f,
            animationSpec =
                infiniteRepeatable(
                    tween(700),
                    RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 60)
                ),
            label = "hueco"
        )
    }
}

/** Sube desde la carpeta, pasa por encima de la repisa y cae en su hueco. */
private fun DrawScope.drawArriving(place: Rect, color: Color, progress: Float) {
    val from = BooksOrigin * density
    val over = minOf(from.y, place.top) - 34 * density
    val isRising = progress < 0.5f
    val half = if (isRising) progress * 2 else progress * 2 - 1
    val x = lerp(from.x, place.left, progress)
    val y = if (isRising) lerp(from.y, over, half) else lerp(over, place.top, half)
    val angle = if (isRising) -7f * half else -7f * (1 - half)
    val now = Rect(Offset(x, y), place.size)
    rotate(angle, now.center) { drawSpine(now, color) }
}

private fun DrawScope.drawSpot(place: Rect, color: Color, alpha: Float) {
    val width = 2.dp.toPx()
    val outline =
        Path().apply {
            moveTo(place.left + width / 2, place.bottom)
            lineTo(place.left + width / 2, place.top + width / 2)
            lineTo(place.right - width / 2, place.top + width / 2)
            lineTo(place.right - width / 2, place.bottom)
        }
    drawPath(outline, color, alpha, Stroke(width, pathEffect = dashes(width)))
}

private fun dashes(width: Float) =
    PathEffect.dashPathEffect(floatArrayOf(width * 2.7f, width * 1.7f))

/** @property turn cambia los colores de los libros que asoman. */
private class FolderInScene(val step: Step, val name: String?, val turn: Int)

/** La tabla de abajo: la carpeta y, mientras se revisa, el logo. */
@Composable
private fun Floor(
    folder: FolderInScene,
    entered: () -> Float,
    aside: () -> Float,
    modifier: Modifier
) {
    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics {}) {
        val centered = (maxWidth - FolderWidth) / 2
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .size(FolderWidth, FolderHeight)
                .graphicsLayer {
                    translationX = lerp(centered.toPx(), 4.dp.toPx(), aside())
                    if (folder.step == Step.SCAN) {
                        translationY = -46.dp.toPx() * (1 - Landing.transform(entered()))
                        alpha = entered().coerceIn(0f, 1f)
                    }
                }
        ) {
            SceneFolder(folder)
        }
        if (folder.step == Step.SCAN) {
            AnimatedLogo(
                Modifier
                    .align(Alignment.BottomEnd)
                    // El libro del logo apoya en la tabla.
                    .offset(x = (-2).dp, y = 9.dp)
                    .width(148.dp)
                    .graphicsLayer { alpha = aside() }
            )
        }
    }
}

@Composable
private fun SceneFolder(folder: FolderInScene) {
    val colors = LocalBookColors.current
    val soft = colors.onBackgroundSoft
    val ink = colors.onBackground
    val shapes = remember { FolderShapes() }
    Canvas(Modifier.fillMaxSize()) {
        scale(density, pivot = Offset.Zero) { with(shapes) { drawFolder(folder, soft, ink) } }
    }
    if (folder.name == null) return
    LightPaper(isSystemInDarkTheme()) { paper ->
        // La etiqueta es parte del dibujo: no crece con la letra.
        val fontSize = with(LocalDensity.current) { 15.dp.toSp() }
        Box(Modifier.fillMaxSize().padding(bottom = 24.dp), Alignment.BottomCenter) {
            Text(
                text = folder.name,
                modifier =
                    Modifier
                        .fillMaxWidth(0.7f)
                        .shadow(1.dp, RoundedCornerShape(2.dp))
                        .background(paper)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                style = LabelStyle.copy(fontSize = fontSize, lineHeight = fontSize * 1.3f),
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1
            )
        }
    }
}

/** La carpeta, en las medidas de la lámina: 196 de ancho y 150 de alto. */
private class FolderShapes {
    private val outline =
        path("M4 62V30q0-6 6-6h52l12 14h112q6 0 6 6v18M2 64h192l-6 84H8z")
    private val back = path("M4 30q0-6 6-6h52l12 14h112q6 0 6 6v104H4z")
    private val front = path("M0 64h196l-6 86H6z")

    fun DrawScope.drawFolder(folder: FolderInScene, soft: Color, ink: Color) {
        val dashed =
            Stroke(
                width = 2.5f,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
            )
        if (folder.step == Step.CHOOSE) {
            drawPath(outline, soft, style = dashed)
            drawLine(ink, Offset(98f, 86f), Offset(98f, 126f), 5f, StrokeCap.Round)
            drawLine(ink, Offset(78f, 106f), Offset(118f, 106f), 5f, StrokeCap.Round)
            return
        }
        val hasBooks = folder.step == Step.SCAN
        drawPath(back, if (hasBooks) Color(0xFF5679AC) else Color(0xFF71807C))
        if (hasBooks) {
            BookTops.forEachIndexed { index, top ->
                drawRoundRect(
                    color = SpotColors[(index + folder.turn) % SpotColors.size],
                    topLeft = Offset(82f + index * 17, top),
                    size = Size(14.5f, 80f),
                    cornerRadius = CornerRadius(1.5f)
                )
            }
        } else {
            val missing = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
            MissingTops.forEachIndexed { index, top ->
                val left = 82f + index * 17
                val book =
                    Path().apply {
                        moveTo(left, 80f)
                        lineTo(left, top)
                        lineTo(left + 13, top)
                        lineTo(left + 13, 80f)
                    }
                drawPath(book, soft, style = missing)
            }
        }
        drawPath(front, if (hasBooks) Color(0xFF7FA3D1) else Color(0xFF9AA8A4))
        drawRect(Color.White.copy(alpha = 0.53f), Offset(0f, 63f), Size(196f, 2.5f))
    }

    private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

    private companion object {
        val BookTops = listOf(16f, 6f, 20f, 10f, 22f, 13f)
        val MissingTops = listOf(18f, 8f, 22f, 12f, 24f, 15f)
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun FirstScanScenePreview() {
    RaccoonTailTheme {
        Surface(color = LocalBookColors.current.background) {
            FirstScanScene(MainContent.NoFolders, onChooseFolder = {}, onUseBackup = {})
        }
    }
}
