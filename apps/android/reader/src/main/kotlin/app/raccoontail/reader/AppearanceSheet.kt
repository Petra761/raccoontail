package app.raccoontail.reader

import android.icu.text.NumberFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.OptionCard
import app.raccoontail.design.PaperShape
import app.raccoontail.design.RulerSlider
import app.raccoontail.design.TabAction
import app.raccoontail.design.TabSheet
import app.raccoontail.design.obi
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.BookPalette

/** Por dónde empieza el interlineado cuando se toca por primera vez. */
private const val FIRST_LINE_HEIGHT = 1.5f

/** Cómo se ve el texto (V23). Cada cambio se ve al momento en la página de detrás. */
@Composable
internal fun AppearanceSheet(
    settings: ReaderSettings,
    palette: BookPalette?,
    onChange: (ReaderSettings) -> Unit,
    onClose: () -> Unit
) {
    TabSheet(
        title = stringResource(R.string.reader_appearance),
        onDismiss = onClose,
        dimsBehind = false,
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FontOptions(settings.font) { onChange(settings.copy(font = it)) }
            TextRulers(settings, onChange)
            BackgroundOptions(settings.background.visibleWith(palette), palette) {
                onChange(settings.copy(background = it))
            }
            ModeOptions(settings.scroll) { onChange(settings.copy(scroll = it)) }
        }
    }
}

@Composable
private fun FontOptions(chosen: ReaderFont, onChoose: (ReaderFont) -> Unit) {
    OptionRows(stringResource(R.string.reader_font), ReaderFont.entries) { font, modifier ->
        OptionCard(
            label = stringResource(font.label),
            selected = font == chosen,
            onClick = { onChoose(font) },
            modifier = modifier
        ) {
            Sample(font = sampleFont(font), size = 28.sp, height = 56)
        }
    }
}

@Composable
private fun TextRulers(settings: ReaderSettings, onChange: (ReaderSettings) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getInstance(locale) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        RulerSlider(
            label = stringResource(R.string.reader_font_size),
            valueText = formatPercent(settings.fontSize / 100f),
            steps = remember { ReaderSettings.FONT_SIZES.map(Int::toFloat) },
            value = settings.fontSize.toFloat(),
            onChange = { onChange(settings.copy(fontSize = it.toInt())) },
            less = { SizeLetter(15.sp) },
            more = { SizeLetter(26.sp) }
        )
        RulerSlider(
            label = stringResource(R.string.reader_line_height),
            valueText =
                settings.lineHeight?.let { number.format(it.toDouble()) }
                    ?: stringResource(R.string.reader_line_height_original),
            steps = ReaderSettings.LINE_HEIGHTS,
            value = settings.lineHeight,
            whenUnset = FIRST_LINE_HEIGHT,
            onChange = { onChange(settings.copy(lineHeight = it)) },
            less = { RulerIcon(R.drawable.reader_ic_lines_close) },
            more = { RulerIcon(R.drawable.reader_ic_lines_apart) }
        )
        RulerSlider(
            label = stringResource(R.string.reader_margins),
            valueText = formatPercent(settings.margins / 100f),
            steps = remember { ReaderSettings.MARGINS.map(Int::toFloat) },
            value = settings.margins.toFloat(),
            onChange = { onChange(settings.copy(margins = it.toInt())) },
            less = { RulerIcon(R.drawable.reader_ic_margins_narrow) },
            more = { RulerIcon(R.drawable.reader_ic_margins_wide) }
        )
    }
}

@Composable
private fun BackgroundOptions(
    chosen: PageBackground,
    palette: BookPalette?,
    onChoose: (PageBackground) -> Unit
) {
    // "Tomo" solo se ofrece si la portada tiene colores.
    val backgrounds =
        PageBackground.entries.filter { it != PageBackground.VOLUME || palette != null }
    OptionRows(stringResource(R.string.reader_background), backgrounds) { background, modifier ->
        val colors = background.colors(palette)
        OptionCard(
            label = stringResource(background.label),
            selected = background == chosen,
            onClick = { onChoose(background) },
            modifier = modifier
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
private fun ModeOptions(isScroll: Boolean, onChoose: (Boolean) -> Unit) {
    OptionRows(stringResource(R.string.reader_mode), listOf(false, true)) { scroll, modifier ->
        ModeButton(
            icon = if (scroll) R.drawable.reader_ic_scroll else R.drawable.reader_ic_pages,
            label =
                stringResource(
                    if (scroll) R.string.reader_mode_scroll else R.string.reader_mode_pages
                ),
            selected = scroll == isScroll,
            onClick = { onChoose(scroll) },
            modifier = modifier
        )
    }
}

/** Opciones de un grupo, repartidas a lo ancho. Con la letra grande, de dos en dos. */
@Composable
private fun <T> OptionRows(
    name: String,
    options: List<T>,
    option: @Composable (T, Modifier) -> Unit
) {
    val perRow = if (LocalDensity.current.fontScale > LARGE_TEXT) 2 else options.size
    Column(
        modifier =
            Modifier.selectableGroup().semantics { contentDescription = name },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (row in options.chunked(perRow)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (item in row) option(item, Modifier.weight(1f))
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
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBookColors.current
    val color = if (selected) colors.onMain else colors.onPaperSoft
    Row(
        modifier =
            modifier
                .clip(PaperShape)
                .then(
                    if (selected) {
                        Modifier.obi(colors.main, colors.accent)
                    } else {
                        Modifier.background(colors.sheet)
                    }
                ).border(1.dp, colors.line, PaperShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, tint = color)
        Text(text = label, color = color, style = LabelStyle)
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
