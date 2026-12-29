package app.raccoontail.reader

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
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
import androidx.core.view.descendants
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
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

/** Cada cuánto se mira si la página ya cambió: un fotograma. */
private val FRAME = 16.milliseconds

/** Lo más que se espera a que una página se vuelva a cargar. */
private val RELOAD = 3.seconds

/** Lo que tarda en asentarse una página recién pasada. */
private val SETTLE = 100.milliseconds

/** Dónde se leía al abrir la apariencia: la página exacta y el primer párrafo que se veía. */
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

    /** La página está cambiando de aspecto. */
    private var isChanging = false

    /** Lo que mide la página sujeta, para las guías. */
    var measure: PageMeasure? by mutableStateOf(null)
        private set

    /** La página sujeta, tal como estaba la última vez que se miró. */
    private var heldPage: HeldPage? = null
        set(value) {
            field = value
            measure = value?.measure?.lowered(by = fragment?.pageTop() ?: 0f)
        }

    /**
     * Sujeta el párrafo que se está leyendo, para que no se mueva mientras se cambia la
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
        heldPage = fragment.holdPage(ValueAnimator.areAnimatorsEnabled())
    }

    /** Suelta el párrafo. Si al final no se cambió nada, vuelve a la página exacta. */
    suspend fun releasePlace() {
        val place = heldPlace ?: return
        heldPlace = null
        // Con un cambio a medias, lo suelta `apply` cuando la página esté lista.
        if (!isChanging) letGo(place)
    }

    private suspend fun letGo(place: HeldPlace) {
        val fragment = fragment ?: return
        val isHeld = heldPage != null
        heldPage = null
        if (!isHeld) return
        val paragraph = fragment.firstVisibleElementLocator()
        fragment.releasePage()
        val preferences = appliedPreferences ?: return
        when {
            preferences == place.preferences || preferences.hasSameLayoutAs(place.preferences) ->
                goTo(place.page)

            // En cascada el párrafo ya está a su altura. En páginas, Readium tiene que saber en
            // cuál quedó para pasar bien a la siguiente.
            preferences.scroll != true -> paragraph?.let(::goTo)
        }
    }

    /** Qué cambia en la página con [preferences]. Solo se enseña con la apariencia abierta. */
    fun changeTo(preferences: EpubPreferences): PageChange? =
        appliedPreferences?.takeIf { heldPlace != null }?.let(preferences::changeFrom)

    /**
     * Cambia la apariencia sin volver a crear las páginas ni perder el sitio. Termina cuando la
     * página ya tiene su aspecto nuevo.
     */
    suspend fun apply(preferences: EpubPreferences) {
        val fragment = fragment ?: return
        val change = changeTo(preferences)
        fragment.submitPreferences(preferences)
        appliedPreferences = preferences

        val place = heldPlace ?: return
        val held = heldPage
        isChanging = true
        try {
            when {
                change == null -> Unit
                held == null -> returnTo(place, preferences)
                change == PageChange.MODE -> awaitReload(fragment, held)
                else -> awaitChange(fragment, held)
            }
        } finally {
            isChanging = false
        }
        // Mientras tanto se cerró la hoja.
        if (heldPlace == null) letGo(place)
    }

    /** La página enseña cómo se lee en el modo elegido. */
    suspend fun nudge() {
        fragment?.nudgeHeldPage()
    }

    /** Vuelve a medir la página, por si se movió algo después del cambio. */
    suspend fun measureAgain() {
        if (heldPage != null) heldPage = fragment?.heldPage() ?: heldPage
    }

    private suspend fun awaitChange(fragment: EpubNavigatorFragment, before: HeldPage) {
        withTimeoutOrNull(REFLOW) {
            while (true) {
                val now = fragment.heldPage() ?: return@withTimeoutOrNull
                if (now.changes > before.changes) heldPage = now
                if (now.changes > before.changes && now.isReady) return@withTimeoutOrNull
                delay(FRAME)
            }
        }
        fragment.awaitDrawn()
    }

    /** Al cambiar de modo, Readium carga la página de nuevo: hay que volver a sujetarla. */
    private suspend fun awaitReload(fragment: EpubNavigatorFragment, before: HeldPage) {
        withTimeoutOrNull(RELOAD) {
            // Mientras responda, es la página anterior.
            while (fragment.heldPage() != null) delay(FRAME)
            while (true) {
                heldPage =
                    fragment.holdPage(ValueAnimator.areAnimatorsEnabled(), before.index, before.top)
                        ?: heldPage
                if (heldPage !== before) break
                delay(FRAME)
            }
        }
        // Readium salta a su porcentaje un momento después de cargar.
        delay(REFLOW)
        fragment.placeHeldPage()
        measureAgain()
        fragment.awaitDrawn()
    }

    /** Para los libros en los que no se puede sujetar nada: salta al párrafo. */
    private suspend fun returnTo(place: HeldPlace, preferences: EpubPreferences) {
        if (preferences.hasSameLayoutAs(place.preferences)) return goTo(place.page)
        delay(REFLOW)
        goTo(place.paragraph ?: place.page)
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
    onFirstPageShown: () -> Unit,
    onPageChanged: (Locator) -> Unit,
    onPageMeasured: (VisiblePage?) -> Unit,
    onEndShown: (page: Locator?) -> Unit,
    onPageTurned: () -> Unit,
    onPastEnd: () -> Unit,
    onCenterTap: () -> Unit,
    onImageTap: (Url) -> Boolean,
    onLinkTap: (link: Link, footnote: String?) -> Unit,
    transition: PageTransition,
    modifier: Modifier = Modifier
) {
    if (!rememberPagesAreOffline()) return

    val fragmentManager = activity.supportFragmentManager
    val containerId = remember { View.generateViewId() }
    val currentOnFirstPageShown by rememberUpdatedState(onFirstPageShown)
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
        fragment?.awaitFirstPage()
        if (fragment != null) currentOnFirstPageShown()
    }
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
        val change = controller.changeTo(preferences)
        if (change?.needsPhoto == true) {
            val photo = controller.fragment?.publicationView?.photograph(activity.window)
            transition.cover(change, photo)
        }
        controller.apply(preferences)
        transition.reveal()
        if (change == PageChange.MODE) controller.nudge()
        // El texto se repartió de otra forma, aunque el punto del libro sea el mismo.
        delay(REFLOW)
        controller.measureAgain()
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

/** La página que se ve. Readium tiene cargadas también la anterior y la siguiente. */
private fun EpubNavigatorFragment.visiblePageView(): WebView? {
    val seen = Rect()
    return (view as? ViewGroup)
        ?.descendants
        ?.filterIsInstance<WebView>()
        ?.firstOrNull { it.isShown && it.getGlobalVisibleRect(seen) && !seen.isEmpty }
}

/** A cuántos dp del borde de arriba del lector empieza la página: Readium le deja un margen. */
private fun EpubNavigatorFragment.pageTop(): Float {
    val page = visiblePageView() ?: return 0f
    val top = page.locationInWindow().y - publicationView.locationInWindow().y
    return top / page.resources.displayMetrics.density
}

/** Readium esconde cada página hasta que termina de cargarla, y avisa de ella bastante antes. */
private suspend fun EpubNavigatorFragment.awaitFirstPage() {
    withTimeoutOrNull(RELOAD) {
        while (visiblePageView() == null) delay(FRAME)
    }
    awaitDrawn()
}

/** Espera a que la página que se ve esté dibujada tal como está ahora por dentro. */
private suspend fun EpubNavigatorFragment.awaitDrawn() {
    val page = visiblePageView() ?: return
    withTimeoutOrNull(REFLOW) {
        suspendCancellableCoroutine { waiting ->
            page.postVisualStateCallback(
                0,
                object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) = waiting.resume(Unit)
                }
            )
        }
    }
    // Ese aspecto se dibuja en el fotograma siguiente.
    delay(FRAME)
}

/** La imagen que se tocó, como dirección dentro del libro. */
@OptIn(ExperimentalReadiumApi::class)
private fun TapEvent.tappedImage(): Url? = when (val content = targetElement?.content) {
    is Content.ImageElement -> content.embeddedLink.url()

    // Dentro de un dibujo svg, Readium da el dibujo entero.
    is Content.SvgElement ->
        content.svg
            .let { Jsoup.parse(it).selectFirst("image")?.imageSource() }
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
