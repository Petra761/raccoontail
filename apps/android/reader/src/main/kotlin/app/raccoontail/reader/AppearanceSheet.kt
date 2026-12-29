package app.raccoontail.reader

import android.icu.text.NumberFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toOffset
import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.OptionCard
import app.raccoontail.design.OptionGap
import app.raccoontail.design.PaperShape
import app.raccoontail.design.RulerSlider
import app.raccoontail.design.TabAction
import app.raccoontail.design.TabSheet
import app.raccoontail.design.slidingObi
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.BookPalette

/** Por dónde empieza el interlineado cuando se toca por primera vez. */
private const val FIRST_LINE_HEIGHT = 1.5f

/**
 * Cómo se ve el texto (V23). Cada cambio se ve al momento en la página de detrás. Mientras se
 * arrastra una regla, el resto de la hoja se aparta para no taparla.
 *
 * @param place aquí se anota dónde está la hoja, para que la página nueva salga de lo tocado.
 * @param onMeasure avisa de lo que se cambia con una regla.
 */
@Composable
internal fun AppearanceSheet(
    settings: ReaderSettings,
    palette: BookPalette?,
    place: SheetPlace,
    onChange: (ReaderSettings) -> Unit,
    onMeasure: (Measuring) -> Unit,
    onClose: () -> Unit
) {
    var dragged by remember { mutableStateOf<TextMeasure?>(null) }
    // De 1, la hoja entera, a 0, solo la regla que se arrastra.
    val presence = animateFloatAsState(if (dragged == null) 1f else 0f, tween(200))
    val aside =
        Modifier.graphicsLayer {
            alpha = presence.value
            translationY = (1f - presence.value) * 14.dp.toPx()
        }
    TabSheet(
        title = stringResource(R.string.reader_appearance),
        onDismiss = onClose,
        dimsBehind = false,
        paperAlpha = presence::value,
        action =
            if (settings.isTextChanged) {
                {
                    TabAction(
                        text = stringResource(R.string.reader_appearance_reset),
                        onClick = { onChange(settings.withOriginalText()) }
                    )
                }
            } else {
                null
            }
    ) {
        Column(
            modifier = Modifier.onGloballyPositioned { place.top = it.positionOnScreen().y },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FontOptions(settings.font, aside) { onChange(settings.copy(font = it)) }
            TextRulers(
                settings = settings,
                dragged = { dragged },
                presence = presence::value,
                onChange = onChange,
                onMeasure = { measuring ->
                    dragged = measuring.what.takeIf { measuring.isDragging }
                    onMeasure(measuring)
                }
            )
            BackgroundOptions(settings.background.visibleWith(palette), palette, place, aside) {
                onChange(settings.copy(background = it))
            }
            ModeOptions(settings.scroll, aside) { onChange(settings.copy(scroll = it)) }
        }
    }
}

@Composable
private fun FontOptions(chosen: ReaderFont, modifier: Modifier, onChoose: (ReaderFont) -> Unit) {
    val name = stringResource(R.string.reader_font)
    OptionRows(name, ReaderFont.entries, chosen, modifier) { font, itemModifier, bandOffset ->
        OptionCard(
            label = stringResource(font.label),
            selected = font == chosen,
            onClick = { onChoose(font) },
            modifier = itemModifier,
            bandOffset = bandOffset
        ) {
            Sample(font = sampleFont(font), size = 28.sp, height = 56)
        }
    }
}

/**
 * @param dragged la regla que se arrastra. Es una función para saberlo al momento, sin esperar a que
 *   la hoja se vuelva a dibujar.
 * @param presence cuánto se ve lo que no se arrastra, de 0 a 1.
 */
@Composable
private fun TextRulers(
    settings: ReaderSettings,
    dragged: () -> TextMeasure?,
    presence: () -> Float,
    onChange: (ReaderSettings) -> Unit,
    onMeasure: (Measuring) -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getInstance(locale) }
    val paper = LocalBookColors.current.paper

    fun change(what: TextMeasure, settings: ReaderSettings) {
        if (dragged() == null) onMeasure(Measuring(what, isDragging = false))
        onChange(settings)
    }

    /** La regla que se arrastra se queda, sobre su propio papel. Las demás se van. */
    fun rulerModifier(what: TextMeasure) = if (dragged() == null || dragged() == what) {
        Modifier.drawBehind { drawRulerPaper(paper, alpha = 1f - presence()) }
    } else {
        Modifier.graphicsLayer { alpha = presence() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RulerSlider(
            label = stringResource(R.string.reader_font_size),
            valueText = formatPercent(settings.fontSize / 100f),
            steps = remember { ReaderSettings.FONT_SIZES.map(Int::toFloat) },
            value = settings.fontSize.toFloat(),
            onChange = { change(TextMeasure.SIZE, settings.copy(fontSize = it.toInt())) },
            onDragChange = { onMeasure(Measuring(TextMeasure.SIZE, it)) },
            less = { SizeLetter(15.sp) },
            more = { SizeLetter(26.sp) },
            modifier = rulerModifier(TextMeasure.SIZE)
        )
        RulerSlider(
            label = stringResource(R.string.reader_line_height),
            valueText =
                settings.lineHeight?.let { number.format(it.toDouble()) }
                    ?: stringResource(R.string.reader_line_height_original),
            steps = ReaderSettings.LINE_HEIGHTS,
            value = settings.lineHeight,
            whenUnset = FIRST_LINE_HEIGHT,
            onChange = { change(TextMeasure.LINES, settings.copy(lineHeight = it)) },
            onDragChange = { onMeasure(Measuring(TextMeasure.LINES, it)) },
            less = { RulerIcon(R.drawable.reader_ic_lines_close) },
            more = { RulerIcon(R.drawable.reader_ic_lines_apart) },
            modifier = rulerModifier(TextMeasure.LINES)
        )
        RulerSlider(
            label = stringResource(R.string.reader_margins),
            valueText = formatPercent(settings.margins / 100f),
            steps = remember { ReaderSettings.MARGINS.map(Int::toFloat) },
            value = settings.margins.toFloat(),
            onChange = { change(TextMeasure.MARGINS, settings.copy(margins = it.toInt())) },
            onDragChange = { onMeasure(Measuring(TextMeasure.MARGINS, it)) },
            less = { RulerIcon(R.drawable.reader_ic_margins_narrow) },
            more = { RulerIcon(R.drawable.reader_ic_margins_wide) },
            modifier = rulerModifier(TextMeasure.MARGINS)
        )
    }
}

/** Una tira de papel algo más grande que la regla, con un filo de sombra. */
private fun DrawScope.drawRulerPaper(paper: Color, alpha: Float) {
    if (alpha == 0f) return
    val corner = CornerRadius(8.dp.toPx())
    for (margin in listOf(10.dp, 6.dp)) {
        val extra = margin.toPx()
        drawRoundRect(
            color = if (margin == 6.dp) paper else Color.Black,
            topLeft = Offset(-extra, -extra),
            size = Size(size.width + 2 * extra, size.height + 2 * extra),
            cornerRadius = corner,
            alpha = if (margin == 6.dp) alpha else alpha * 0.14f
        )
    }
}

@Composable
private fun BackgroundOptions(
    chosen: PageBackground,
    palette: BookPalette?,
    place: SheetPlace,
    modifier: Modifier,
    onChoose: (PageBackground) -> Unit
) {
    // "Tomo" solo se ofrece si la portada tiene colores.
    val backgrounds =
        PageBackground.entries.filter { it != PageBackground.VOLUME || palette != null }
    val name = stringResource(R.string.reader_background)
    OptionRows(name, backgrounds, chosen, modifier) { background, itemModifier, bandOffset ->
        val center = remember { mutableStateOf(Offset.Zero) }
        val colors = background.colors(palette)
        OptionCard(
            label = stringResource(background.label),
            selected = background == chosen,
            onClick = {
                place.paper = center.value
                onChoose(background)
            },
            modifier =
                itemModifier.onGloballyPositioned {
                    center.value =
                        it.positionOnScreen() + it.size.center.toOffset()
                },
            bandOffset = bandOffset
        ) {
            Sample(
                font = FontFamily.Serif,
                size = 22.sp,
                height = 46,
                color = rgb(colors.text),
                modifier = Modifier.background(rgb(colors.page))
            )
        }
    }
}

@Composable
private fun ModeOptions(isScroll: Boolean, modifier: Modifier, onChoose: (Boolean) -> Unit) {
    val name = stringResource(R.string.reader_mode)
    val modes = listOf(false, true)
    OptionRows(name, modes, isScroll, modifier) { scroll, itemModifier, bandOffset ->
        ModeButton(
            icon = if (scroll) R.drawable.reader_ic_scroll else R.drawable.reader_ic_pages,
            label =
                stringResource(
                    if (scroll) R.string.reader_mode_scroll else R.string.reader_mode_pages
                ),
            direction =
                stringResource(
                    if (scroll) R.string.reader_mode_scroll_way else R.string.reader_mode_pages_way
                ),
            selected = scroll == isScroll,
            onClick = { onChoose(scroll) },
            bandOffset = bandOffset,
            modifier = itemModifier
        )
    }
}

/**
 * Opciones de un grupo, repartidas a lo ancho. Con la letra grande, de dos en dos. La faja se
 * desliza hasta la elegida: cada opción recibe a cuántas de ella está.
 */
@Composable
private fun <T> OptionRows(
    name: String,
    options: List<T>,
    chosen: T,
    modifier: Modifier,
    option: @Composable (T, Modifier, bandOffset: () -> Float) -> Unit
) {
    val perRow = if (LocalDensity.current.fontScale > LARGE_TEXT) 2 else options.size
    val chosenIndex = options.indexOf(chosen)
    val band =
        animateFloatAsState(
            targetValue = chosenIndex.toFloat(),
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f)
        )
    Column(
        modifier =
            modifier.selectableGroup().semantics { contentDescription = name },
        verticalArrangement = Arrangement.spacedBy(OptionGap)
    ) {
        for (row in options.indices.chunked(perRow)) {
            Row(horizontalArrangement = Arrangement.spacedBy(OptionGap)) {
                for (index in row) {
                    option(options[index], Modifier.weight(1f)) {
                        // En varias filas no hay por dónde deslizarse: cambia de sitio sin más.
                        val place = if (perRow ==
                            options.size
                        ) {
                            band.value
                        } else {
                            chosenIndex.toFloat()
                        }
                        place - index
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "Aa". TalkBack lee el nombre de la opción, no la muestra. */
@Composable
private fun Sample(
    font: FontFamily,
    size: TextUnit,
    height: Int,
    modifier: Modifier = Modifier,
    color: Color = LocalBookColors.current.onPaper
) {
    Box(
        modifier =
            modifier.fillMaxWidth().heightIn(min = height.dp).clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.reader_sample),
            color = color,
            fontFamily = font,
            fontSize = size
        )
    }
}

@Composable
private fun ModeButton(
    @DrawableRes icon: Int,
    label: String,
    direction: String,
    selected: Boolean,
    onClick: () -> Unit,
    bandOffset: () -> Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalBookColors.current
    val color by animateColorAsState(if (selected) colors.onMain else colors.onPaperSoft)
    Row(
        modifier =
            modifier
                .clip(PaperShape)
                .background(colors.sheet)
                .slidingObi(colors.main, colors.accent, bandOffset)
                .border(1.dp, colors.line, PaperShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, tint = color)
        Column {
            Text(text = label, color = color, style = LabelStyle)
            Text(
                text = direction,
                color = color,
                style = LabelStyle.copy(fontSize = 13.sp, lineHeight = 16.sp)
            )
        }
    }
}

/** La "A" pequeña y la grande de los lados del tamaño. */
@Composable
private fun SizeLetter(size: TextUnit) =
    Text(text = "A", fontFamily = DisplayFont, fontSize = size, maxLines = 1)

@Composable
private fun RulerIcon(@DrawableRes icon: Int) =
    Icon(painter = painterResource(icon), contentDescription = null)

/** La letra de cada opción. "Original" cambia con el libro: se enseña una corriente. */
@Composable
private fun sampleFont(font: ReaderFont): FontFamily {
    val assets = LocalContext.current.assets
    return remember(font, assets) {
        when (font) {
            ReaderFont.ORIGINAL -> FontFamily.Serif
            ReaderFont.SERIF -> FontFamily(Font(BundledFont.SERIF.path("Regular"), assets))
            ReaderFont.SANS -> FontFamily.SansSerif
            ReaderFont.LEGIBLE -> FontFamily(Font(BundledFont.LEGIBLE.path("Regular"), assets))
        }
    }
}

@get:StringRes
private val ReaderFont.label: Int
    get() = when (this) {
        ReaderFont.ORIGINAL -> R.string.reader_font_original
        ReaderFont.SERIF -> R.string.reader_font_serif
        ReaderFont.SANS -> R.string.reader_font_sans
        ReaderFont.LEGIBLE -> R.string.reader_font_legible
    }

@get:StringRes
private val PageBackground.label: Int
    get() = when (this) {
        PageBackground.LIGHT -> R.string.reader_background_light
        PageBackground.DARK -> R.string.reader_background_dark
        PageBackground.TINTA -> R.string.reader_background_tinta
        PageBackground.VOLUME -> R.string.reader_background_volume
    }
