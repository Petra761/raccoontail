package app.raccoontail.reader

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jsoup.Jsoup
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.KeyEvent
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.ReadingProgression
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.publication.services.content.Content
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url

private const val FRAGMENT_TAG = "epub-pages"

private const val VOICE_HIGHLIGHT = "voice"

/** Amarillo de resaltador. Readium lo pinta semitransparente, detrás del texto. */
private val VOICE_HIGHLIGHT_COLOR = Color.rgb(255, 193, 7)

/** Cuánto hay que deslizar en la última página para pasar de ella, en dp. */
private const val MINIMUM_END_DRAG = 48

/** Lo que tarda la página en repartir el texto con otra letra. */
private val REFLOW = 300.milliseconds

/** Lo que tarda en asentarse una página recién pasada. */
private val SETTLE = 100.milliseconds

/** Un punto del libro: la página exacta y el primer párrafo que se veía en ella. */
@OptIn(ExperimentalReadiumApi::class)
private class HeldPlace(
    val preferences: EpubPreferences,
    val page: Locator,
    val paragraph: Locator?
)

/** Mando a distancia de las páginas: saltar a otro punto y resaltar la voz. */
@OptIn(ExperimentalReadiumApi::class)
internal class EpubPagesController {
    internal var fragment: EpubNavigatorFragment? by mutableStateOf(null)

    private var appliedPreferences: EpubPreferences? = null

    /** Dónde se leía al empezar a cambiar la apariencia. */
    private var heldPlace: HeldPlace? = null

    fun goTo(link: Link) {
        fragment?.go(link, animated = false)
    }

    fun goTo(url: Url) = goTo(Link(href = url))

    fun goTo(locator: Locator) {
        fragment?.go(locator, animated = false)
    }

    /**
     * Recuerda el párrafo que se está leyendo, para seguir en él mientras se cambia la
     * apariencia. Readium solo conserva el porcentaje, y con otra letra eso es otra página.
     */
    suspend fun holdPlace() {
        val fragment = fragment ?: return
        heldPlace =
            HeldPlace(
                preferences = appliedPreferences ?: return,
                page = fragment.currentLocator.value,
                paragraph = fragment.firstVisibleElementLocator()
            )
    }

    fun releasePlace() {
        heldPlace = null
    }

    /** Cambia la apariencia sin volver a crear las páginas ni perder el sitio. */
    suspend fun apply(preferences: EpubPreferences) {
        val fragment = fragment ?: return
        val previous = appliedPreferences
        fragment.submitPreferences(preferences)
        appliedPreferences = preferences

        val place = heldPlace ?: return
        if (previous?.hasSameLayoutAs(preferences) == true) return
        delay(REFLOW)
        // El párrafo puede empezar en la página anterior: al deshacer se vuelve a la exacta.
        val isUndone = preferences.hasSameLayoutAs(place.preferences)
        goTo(if (isUndone) place.page else place.paragraph ?: place.page)
    }

    /** Qué parte del texto se ve. */
    suspend fun visiblePage(): VisiblePage? = fragment?.visiblePage()

    /** Primer párrafo que se ve en la página. */
    suspend fun firstVisibleParagraph(): Locator? = fragment?.firstVisibleElementLocator()

    /** Resalta [sentence], la frase que lee la voz. Con `null` quita el resaltado. */
    suspend fun highlightVoice(sentence: Locator?) {
        val decorations =
            listOfNotNull(sentence).map { locator ->
                Decoration(
                    id = VOICE_HIGHLIGHT,
                    locator = locator,
                    style = Decoration.Style.Highlight(tint = VOICE_HIGHLIGHT_COLOR)
                )
            }
        fragment?.applyDecorations(decorations, group = VOICE_HIGHLIGHT)
    }
}

/**
 * Páginas del libro. Es el puente entre Compose y el lector de Readium, que es un
 * fragment: una pieza de pantalla anterior a Compose, con su propio ciclo de vida.
 */
@OptIn(ExperimentalReadiumApi::class)
@Composable
internal fun EpubPages(
    publication: Publication,
    initialLocator: Locator?,
    preferences: EpubPreferences,
    controller: EpubPagesController,
    activity: FragmentActivity,
    onPageChanged: (Locator) -> Unit,
    onPageMeasured: (VisiblePage?) -> Unit,
    onEndShown: (page: Locator?) -> Unit,
    onPageTurned: () -> Unit,
    onPastEnd: () -> Unit,
    onCenterTap: () -> Unit,
    onImageTap: (Url) -> Boolean,
    onLinkTap: (link: Link, footnote: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!rememberPagesAreOffline()) return

    val fragmentManager = activity.supportFragmentManager
    val containerId = remember { View.generateViewId() }
    val currentOnPageChanged by rememberUpdatedState(onPageChanged)
    val currentOnPageMeasured by rememberUpdatedState(onPageMeasured)
    val currentOnEndShown by rememberUpdatedState(onEndShown)
    val currentOnPageTurned by rememberUpdatedState(onPageTurned)
    val currentOnPastEnd by rememberUpdatedState(onPastEnd)
    val currentOnCenterTap by rememberUpdatedState(onCenterTap)
    val currentOnImageTap by rememberUpdatedState(onImageTap)
    val currentOnLinkTap by rememberUpdatedState(onLinkTap)

    // Hueco en la pantalla donde se coloca el fragment.
    AndroidView(
        factory = { context -> FragmentContainerView(context).apply { id = containerId } },
        modifier = modifier
    )

    // Pone el fragment al entrar y lo quita al salir de la pantalla.
    DisposableEffect(publication) {
        val endDetector =
            EndDetector(
                minimumDrag = MINIMUM_END_DRAG * activity.resources.displayMetrics.density,
                isRightToLeft = {
                    controller.fragment?.settings?.value?.readingProgression ==
                        ReadingProgression.RTL
                }
            )
        fragmentManager.fragmentFactory =
            EpubNavigatorFactory(publication).createFragmentFactory(
                initialLocator = initialLocator,
                initialPreferences = preferences,
                listener =
                    LinkListener(activity) { link, footnote -> currentOnLinkTap(link, footnote) },
                paginationListener = EndListener(
                    publication = publication,
                    isScrolling = {
                        controller.fragment?.isScrolling ?: preferences.scroll ==
                            true
                    },
                    onEndShown = { page ->
                        endDetector.isAtEnd = page != null
                        currentOnEndShown(page)
                    }
                ),
                configuration =
                    EpubNavigatorFragment.Configuration {
                        // En cascada, deslizar de lado no hace nada: se lee hacia abajo.
                        disablePageTurnsWhileScrolling = true
                        addBundledFonts()
                    }
            )
        fragmentManager.commitNow(allowStateLoss = true) {
            replace(containerId, EpubNavigatorFragment::class.java, null, FRAGMENT_TAG)
        }
        val fragment = fragmentManager.findFragmentByTag(FRAGMENT_TAG) as EpubNavigatorFragment

        // Los toques se ofrecen en orden: primero las ilustraciones, también las del borde.
        // Luego los bordes, que pasan página o bajan la cascada, y al final el centro.
        fragment.addInputListener(
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean =
                    event.tappedImage()?.let { currentOnImageTap(it) } ?: false
            }
        )
        fragment.addInputListener(
            ScrollListener(
                fragment = fragment,
                publication = publication,
                onScrolled = { currentOnPageTurned() },
                onPastEnd = { currentOnPastEnd() }
            )
        )
        // Antes que los bordes: tras la última página ya no hay otra que pasar.
        fragment.addInputListener(
            PastEndListener(fragment, endDetector, onPastEnd = { currentOnPastEnd() })
        )
        fragment.addInputListener(
            PageTurnListener(
                pageTurner =
                    DirectionalNavigationAdapter(
                        navigator = fragment,
                        // Falso con "Quitar animaciones" activado en el celular.
                        animatedTransition = ValueAnimator.areAnimatorsEnabled()
                    ),
                isScrolling = { fragment.isScrolling },
                onPageTurned = { currentOnPageTurned() }
            )
        )
        fragment.addInputListener(
            object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    currentOnCenterTap()
                    return true
                }
            }
        )
        controller.fragment = fragment

        onDispose {
            controller.fragment = null
            if (!fragmentManager.isDestroyed) {
                fragmentManager.commitNow(allowStateLoss = true) { remove(fragment) }
            }
        }
    }

    // Avisa de cada cambio de página mientras el lector está a la vista.
    val fragment = controller.fragment
    LaunchedEffect(fragment) {
        fragment?.repeatOnLifecycle(Lifecycle.State.STARTED) {
            fragment.currentLocator.collectLatest { locator ->
                currentOnPageChanged(locator)
                if (fragment.isScrolling) {
                    val isEnd =
                        publication.isLastPart(locator) &&
                            fragment.scrollPosition()?.isAtEnd == true
                    currentOnEndShown(if (isEnd) locator else null)
                }
                delay(SETTLE)
                currentOnPageMeasured(controller.visiblePage())
            }
        }
    }

    // Cambiar la apariencia no vuelve a crear las páginas: se queda en el mismo punto.
    LaunchedEffect(fragment, preferences) {
        controller.apply(preferences)
        // El texto se repartió de otra forma, aunque el punto del libro sea el mismo.
        delay(REFLOW)
        currentOnPageMeasured(controller.visiblePage())
    }
}

/**
 * Quita las páginas que Android intenta restaurar por su cuenta cuando cerró la app
 * en segundo plano. No puede: no sabe qué libro mostraban. El lector las crea de nuevo.
 *
 * [createActivity] debe llamar a `super.onCreate`, que es donde Android restaura.
 */
fun FragmentActivity.discardRestoredPages(createActivity: () -> Unit) {
    // Fábrica de relleno de Readium: sin ella, la restauración cerraría la app.
    supportFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory()
    createActivity()
    supportFragmentManager.findFragmentByTag(FRAGMENT_TAG)?.let { restored ->
        supportFragmentManager.commitNow { remove(restored) }
    }
}

/** La imagen que se tocó, como dirección dentro del libro. */
@OptIn(ExperimentalReadiumApi::class)
private fun TapEvent.tappedImage(): Url? = when (val content = targetElement?.content) {
    is Content.ImageElement -> content.embeddedLink.url()

    // Dentro de un dibujo svg, Readium da el dibujo entero.
    is Content.SvgElement ->
        content.svg
            ?.let { Jsoup.parse(it).selectFirst("image")?.imageSource() }
            ?.let { content.locator.href.resolve(it) }

    else -> null
}?.normalize()

/**
 * Avisa cuando es el usuario quien pasa la página: tocando un borde, deslizando o con el
 * teclado. Así no se confunde con las páginas que pasa la voz. En cascada no hay páginas: de
 * eso se ocupa [ScrollListener].
 */
@OptIn(ExperimentalReadiumApi::class)
private class PageTurnListener(
    private val pageTurner: InputListener,
    private val isScrolling: () -> Boolean,
    private val onPageTurned: () -> Unit
) : InputListener {
    override fun onTap(event: TapEvent): Boolean =
        !isScrolling() && pageTurner.onTap(event).also { turned -> if (turned) onPageTurned() }

    override fun onKey(event: KeyEvent): Boolean =
        !isScrolling() && pageTurner.onKey(event).also { turned -> if (turned) onPageTurned() }

    override fun onDrag(event: DragEvent): Boolean {
        val sideways = abs(event.offset.x) > abs(event.offset.y)
        if (event.type == DragEvent.Type.End && sideways && !isScrolling()) onPageTurned()
        // El propio lector de Readium mueve la página con el dedo.
        return false
    }
}

/** Avisa cuando se quiere pasar de la última página del libro. */
@OptIn(ExperimentalReadiumApi::class)
private class PastEndListener(
    private val fragment: EpubNavigatorFragment,
    private val detector: EndDetector,
    private val onPastEnd: () -> Unit
) : InputListener {
    override fun onTap(event: TapEvent): Boolean {
        val width = fragment.publicationView.width.toFloat()
        val isPastEnd = !fragment.isScrolling && detector.onTap(event.point.x, width)
        if (isPastEnd) onPastEnd()
        return isPastEnd
    }

    override fun onDrag(event: DragEvent): Boolean {
        if (fragment.isScrolling) return false
        when (event.type) {
            DragEvent.Type.Start -> detector.onDragStart()

            DragEvent.Type.Move -> Unit

            DragEvent.Type.End ->
                if (detector.onDragEnd(event.offset.x, event.offset.y)) onPastEnd()
        }
        return false
    }
}

/**
 * Avisa cuando se ve la última página del libro, y con `null` cuando se ve otra. No sirve en
 * cascada: Readium cuenta cada parte entera como una sola página.
 */
@OptIn(ExperimentalReadiumApi::class)
private class EndListener(
    private val publication: Publication,
    private val isScrolling: () -> Boolean,
    private val onEndShown: (page: Locator?) -> Unit
) : EpubNavigatorFragment.PaginationListener {
    // Las páginas se cuentan dentro de cada archivo interno del libro, desde 0.
    override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
        if (isScrolling()) return
        val isEnd = publication.isLastPart(locator) && pageIndex >= totalPages - 1
        onEndShown(if (isEnd) locator else null)
    }
}

/** [locator] está en el último de los archivos internos del libro. */
private fun Publication.isLastPart(locator: Locator): Boolean =
    readingOrder.indexOfFirstWithHref(locator.href) == readingOrder.lastIndex

/** Decide qué pasa al tocar un enlace del libro. */
@OptIn(ExperimentalReadiumApi::class)
private class LinkListener(
    private val activity: FragmentActivity,
    private val onInternalLink: (link: Link, footnote: String?) -> Unit
) : EpubNavigatorFragment.Listener {
    /** Enlaces a otra parte del libro. */
    @ExperimentalReadiumApi
    override fun shouldFollowInternalLink(
        link: Link,
        context: HyperlinkNavigator.LinkContext?
    ): Boolean {
        val footnote = (context as? HyperlinkNavigator.FootnoteContext)?.noteContent
        onInternalLink(link, footnote?.let { html -> Jsoup.parse(html).text() })
        // Readium no se mueve por su cuenta: lo decide la pantalla del lector.
        return false
    }

    /** Enlaces a internet: se abren en el navegador. */
    @ExperimentalReadiumApi
    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        val uri: Uri = url.toString().toUri()
        // Solo páginas web: un libro no debe poder abrir otras cosas del celular.
        if (uri.scheme != "http" && uri.scheme != "https") return
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            // Sin navegador instalado no hay nada que abrir.
        }
    }
}
