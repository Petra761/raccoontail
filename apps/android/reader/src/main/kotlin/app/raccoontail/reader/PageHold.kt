package app.raccoontail.reader

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi

// Al cambiar la letra o los márgenes, el texto se reparte en otras páginas y lo que se leía
// acaba en otro sitio. Mientras la hoja de apariencia está abierta, este guion vive dentro de la
// página y devuelve el párrafo a su lugar en el mismo instante en que Readium cambia algo, antes
// de que la pantalla lo dibuje. Por eso no se ve ningún salto.

private val PATIENCE = 500.milliseconds

/**
 * Deja en la página el objeto `raccoonHold`. Recibe si puede animar y, tras recargarse la página,
 * qué párrafo sujetar y a qué altura; con -1 elige el primero que empieza en ella.
 */
private const val HOLD =
    """
    (function(isAnimated, wantedIndex, wantedTop) {
        if (window.raccoonHold) window.raccoonHold.release();
        var root = document.documentElement, scroller = document.scrollingElement;
        var BLOCKS = 'p,h1,h2,h3,h4,h5,h6,li,dt,dd,td,pre,blockquote,figure,section,article,div';
        // Solo los bloques sin otros dentro: los párrafos, no los capítulos.
        var leaves = Array.prototype.filter.call(
            document.body.querySelectorAll(BLOCKS),
            function(e) {
                return !e.querySelector(BLOCKS) &&
                    (e.textContent.trim() || e.querySelector('img,svg'));
            });
        var pen = document.createElement('canvas').getContext('2d');
        var EASE = 'cubic-bezier(.2,.8,.2,1)';
        var changes = 0, seen = null, motion = null, isMoved = false;

        /** El ancho de una página, con decimales: sin ellos, el error crece con cada página. */
        function pageWidth() { return visualViewport.width * visualViewport.scale; }
        function isScroll() {
            return root.style.getPropertyValue('--USER__view').indexOf('scroll') >= 0;
        }
        function start(e) { return e.getClientRects()[0]; }
        function startsHere(e) {
            var r = start(e);
            return r && r.left >= -1 && r.left < window.innerWidth &&
                r.top >= -1 && r.top < window.innerHeight;
        }
        function isSeen(r) {
            return r.right > 0 && r.left < window.innerWidth &&
                r.bottom > 0 && r.top < window.innerHeight;
        }
        function isVisible(e) { return Array.prototype.some.call(e.getClientRects(), isSeen); }

        var anchor = leaves[wantedIndex] || leaves.find(startsHere) || leaves.find(isVisible);
        // Un párrafo que viene de la página anterior no puede empezar una: se queda como esté.
        var canBreak = !!anchor && (wantedIndex >= 0 || startsHere(anchor));
        var ownBreak = anchor ? anchor.style.breakBefore : '';
        var top = wantedIndex >= 0 ? wantedTop : (anchor && start(anchor) ? start(anchor).top : 0);

        /** Lo que reparte el texto. Los colores no cuentan. */
        function layout() {
            return Array.prototype.filter.call(root.style, function(name) {
                return !/color|appearance/i.test(name);
            }).map(function(name) {
                return name + ':' + root.style.getPropertyValue(name);
            }).sort().join(';');
        }
        // Avisa de que la página se va a mover: así se mueve ya dibujada, sin repintarla cada vez.
        if (isAnimated) root.style.willChange = 'transform';
        var lastLayout = layout();
        var lastFont = root.style.getPropertyValue('--USER__fontFamily');
        function letterSize() { return anchor ? parseFloat(getComputedStyle(anchor).fontSize) : 1; }
        var lastSize = letterSize();

        /** Pone el párrafo arriba de su página o, en cascada, a la altura en que estaba. */
        function place() {
            if (!anchor) return;
            isMoved = true;
            anchor.style.breakBefore = canBreak && !isScroll() ? 'column' : ownBreak;
            var r = start(anchor);
            if (!r) return;
            if (isScroll()) {
                scroller.scrollTop += r.top - top;
            } else {
                var width = pageWidth();
                scroller.scrollLeft =
                    Math.floor((scroller.scrollLeft + r.left + 1) / width) * width;
            }
        }

        function fontMeasure(style) {
            pen.font = style.fontStyle + ' ' + style.fontWeight + ' 100px ' + style.fontFamily;
            return pen.measureText('H');
        }

        /** Dónde quedan los márgenes, los renglones y la primera línea del párrafo. */
        function measure() {
            var width = pageWidth(), height = window.innerHeight;
            var left = width, right = 0, lines = [], letterTop = 0, letterBottom = 0;
            var range = document.createRange(), size = letterSize();
            leaves.filter(isVisible).forEach(function(leaf) {
                Array.prototype.filter.call(leaf.getClientRects(), isSeen).forEach(function(r) {
                    if (r.width < width / 4) return;
                    left = Math.min(left, r.left);
                    right = Math.max(right, r.right);
                });
                var texts = document.createTreeWalker(leaf, NodeFilter.SHOW_TEXT), text;
                while ((text = texts.nextNode())) {
                    var style = getComputedStyle(text.parentElement);
                    var fontSize = parseFloat(style.fontSize);
                    // Las letras pequeñas de encima (furigana, notas) no son renglones.
                    if (!text.data.trim() || fontSize < size * 0.8) continue;
                    var font = fontMeasure(style);
                    range.selectNodeContents(text);
                    Array.prototype.filter.call(range.getClientRects(), isSeen).forEach(
                        function(r) {
                            var line = r.top + font.fontBoundingBoxAscent * fontSize / 100;
                            if (lines.some(function(y) { return Math.abs(y - line) < 3; })) return;
                            lines.push(line);
                            if (leaf === anchor && !letterBottom) {
                                letterBottom = line;
                                letterTop =
                                    line - font.actualBoundingBoxAscent * fontSize / 100;
                            }
                        });
                }
            });
            if (right <= left) { left = 0; right = width; }
            lines.sort(function(a, b) { return a - b; });
            return {
                left: Math.max(0, left), right: Math.max(0, width - right), lines: lines,
                letterTop: letterTop, letterBottom: letterBottom
            };
        }
        seen = measure();

        function animate(element, frames, duration, easing) {
            motion = element.animate(frames, {duration: duration, easing: easing});
        }

        /** Suaviza el paso de una marca de la regla a la siguiente. */
        function soften(scale, isNewFont) {
            var size = letterSize(), ratio = scale * lastSize / size;
            lastSize = size;
            if (!isAnimated || isNewFont || !anchor || !start(anchor)) return;
            var r = start(anchor);
            root.style.transformOrigin =
                (r.left + scroller.scrollLeft) + 'px ' + (r.top + scroller.scrollTop) + 'px';
            if (Math.abs(ratio - 1) > 0.005) {
                animate(root, [{transform: 'scale(' + ratio + ')'}, {transform: 'none'}], 180, EASE);
            } else {
                // El fondo es de `root`: solo se desvanece el texto.
                animate(document.body, [{opacity: 0.55}, {opacity: 1}], 180, EASE);
            }
        }

        function update() {
            var now = layout();
            if (now !== lastLayout) {
                var scale = 1;
                if (motion) {
                    scale = new DOMMatrix(getComputedStyle(root).transform).a;
                    motion.cancel();
                }
                var font = root.style.getPropertyValue('--USER__fontFamily');
                lastLayout = now;
                place();
                seen = measure();
                soften(scale, font !== lastFont);
                lastFont = font;
            }
            changes++;
        }
        var observer = new MutationObserver(update);
        var STYLE = {attributes: true, attributeFilter: ['style']};
        observer.observe(root, STYLE);

        // La primera vez que se usa una letra, llega un momento después y mueve el texto.
        function onFont() {
            if (!isMoved) return;
            if (motion) motion.cancel();
            place();
            seen = measure();
        }
        document.fonts.addEventListener('loadingdone', onFont);

        window.raccoonHold = {
            place: function() { place(); seen = measure(); },
            /** Enseña una vez el gesto de leer así: de lado o hacia abajo. */
            nudge: function() {
                if (!isAnimated) return;
                var to = isScroll() ? 'translateY(-22vh)' : 'translateX(-42vw)';
                animate(root, [
                    {transform: 'none', easing: 'ease-in-out'}, {transform: to, offset: 0.45},
                    {transform: to, offset: 0.55, easing: 'ease-in-out'}, {transform: 'none'}
                ], 900, 'linear');
            },
            state: function() {
                return {
                    changes: changes, isReady: document.fonts.status === 'loaded',
                    index: leaves.indexOf(anchor), top: anchor && start(anchor) ? top : 0,
                    page: seen
                };
            },
            release: function() {
                observer.disconnect();
                document.fonts.removeEventListener('loadingdone', onFont);
                if (motion) motion.cancel();
                root.style.transformOrigin = '';
                root.style.willChange = '';
                // Sin el corte, el texto se corre: se busca de nuevo la página del párrafo.
                canBreak = false;
                if (isMoved) place();
                delete window.raccoonHold;
            }
        };
        return window.raccoonHold.state();
    })
    """

/**
 * Lo que mide la página ahora mismo, en dp desde su esquina de arriba.
 *
 * @property left el margen izquierdo, y [right], el derecho.
 * @property lines dónde se apoya cada renglón.
 * @property letterTop la altura de una mayúscula de la primera línea, de aquí a [letterBottom].
 */
internal data class PageMeasure(
    val left: Float,
    val right: Float,
    val lines: List<Float>,
    val letterTop: Float,
    val letterBottom: Float
)

/** Las mismas medidas cuando la página empieza [by] dp más abajo que la pantalla. */
internal fun PageMeasure.lowered(by: Float) = copy(
    lines = lines.map { it + by },
    letterTop = letterTop + by,
    letterBottom = letterBottom + by
)

/** Un punto entre dos medidas: con [part] 0 es [from] y con 1, [to]. */
internal fun measureBetween(from: PageMeasure, to: PageMeasure, part: Float): PageMeasure {
    fun mix(a: Float, b: Float) = a + (b - a) * part
    return PageMeasure(
        left = mix(from.left, to.left),
        right = mix(from.right, to.right),
        // Los renglones que antes no cabían salen desde el último que había.
        lines =
            to.lines.mapIndexed { index, line ->
                mix(from.lines.getOrNull(index) ?: from.lines.lastOrNull() ?: line, line)
            },
        letterTop = mix(from.letterTop, to.letterTop),
        letterBottom = mix(from.letterBottom, to.letterBottom)
    )
}

/**
 * La página con un párrafo sujeto.
 *
 * @property changes cuántas veces ha cambiado su aspecto desde que se sujetó.
 * @property isReady ya llegaron las letras que usa.
 * @property index qué párrafo es, contando desde el principio del archivo, y [top], su altura.
 */
internal data class HeldPage(
    val changes: Int,
    val isReady: Boolean,
    val index: Int,
    val top: Float,
    val measure: PageMeasure
)

/** Entiende lo que responde [HOLD]. Es `null` si no hay página, o si no sujeta nada. */
internal fun heldPageFrom(answer: String?): HeldPage? = try {
    val state = JSONObject(answer.orEmpty())
    val page = state.getJSONObject("page")
    val lines = page.getJSONArray("lines")

    fun number(name: String) = page.getDouble(name).toFloat()
    HeldPage(
        changes = state.getInt("changes"),
        isReady = state.getBoolean("isReady"),
        index = state.getInt("index"),
        top = state.getDouble("top").toFloat(),
        measure =
            PageMeasure(
                left = number("left"),
                right = number("right"),
                lines = List(lines.length()) { lines.getDouble(it).toFloat() },
                letterTop = number("letterTop"),
                letterBottom = number("letterBottom")
            )
    )
} catch (_: JSONException) {
    null
}

/** Sujeta el párrafo [index], o el primero que empieza en la página si es `null`. */
@OptIn(ExperimentalReadiumApi::class)
internal suspend fun EpubNavigatorFragment.holdPage(
    isAnimated: Boolean,
    index: Int? = null,
    top: Float = 0f
): HeldPage? = heldPageFrom(askPage("$HOLD($isAnimated, ${index ?: -1}, $top)"))

/** Cómo está la página sujeta. */
internal suspend fun EpubNavigatorFragment.heldPage(): HeldPage? =
    heldPageFrom(askPage("window.raccoonHold ? window.raccoonHold.state() : null"))

/** Vuelve a poner el párrafo en su sitio, si algo lo movió. */
internal suspend fun EpubNavigatorFragment.placeHeldPage() {
    askPage("window.raccoonHold && window.raccoonHold.place()")
}

/** La página hace una vez el gesto de leer en su modo: de lado o hacia abajo. */
internal suspend fun EpubNavigatorFragment.nudgeHeldPage() {
    askPage("window.raccoonHold && window.raccoonHold.nudge()")
}

internal suspend fun EpubNavigatorFragment.releasePage() {
    askPage("window.raccoonHold && window.raccoonHold.release()")
}

/** Una página que Readium está quitando no responde nunca: no se la espera más de [PATIENCE]. */
@OptIn(ExperimentalReadiumApi::class)
private suspend fun EpubNavigatorFragment.askPage(script: String): String? =
    withTimeoutOrNull(PATIENCE) { evaluateJavascript(script) }
