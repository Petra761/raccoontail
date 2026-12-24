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
import org.jsoup.Jsoup
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.KeyEvent
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url

private const val FRAGMENT_TAG = "epub-pages"

private const val VOICE_HIGHLIGHT = "voice"

/** Amarillo de resaltador. Readium lo pinta semitransparente, detrás del texto. */
private val VOICE_HIGHLIGHT_COLOR = Color.rgb(255, 193, 7)

/** Mando a distancia de las páginas: saltar a otro punto y resaltar la voz. */
internal class EpubPagesController {
    internal var fragment: EpubNavigatorFragment? by mutableStateOf(null)

    fun goTo(link: Link) {
        fragment?.go(link, animated = false)
    }

    fun goTo(url: Url) = goTo(Link(href = url))

    fun goTo(locator: Locator) {
        fragment?.go(locator, animated = false)
    }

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
    controller: EpubPagesController,
    activity: FragmentActivity,
    onPageChanged: (Locator) -> Unit,
    onEndShown: (page: Locator?) -> Unit,
    onPageTurned: () -> Unit,
    onCenterTap: () -> Unit,
    onLinkTap: (link: Link, footnote: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!rememberPagesAreOffline()) return

    val fragmentManager = activity.supportFragmentManager
    val containerId = remember { View.generateViewId() }
    val currentOnPageChanged by rememberUpdatedState(onPageChanged)
    val currentOnEndShown by rememberUpdatedState(onEndShown)
    val currentOnPageTurned by rememberUpdatedState(onPageTurned)
    val currentOnCenterTap by rememberUpdatedState(onCenterTap)
    val currentOnLinkTap by rememberUpdatedState(onLinkTap)

    // Hueco en la pantalla donde se coloca el fragment.
    AndroidView(
        factory = { context -> FragmentContainerView(context).apply { id = containerId } },
        modifier = modifier
    )

    // Pone el fragment al entrar y lo quita al salir de la pantalla.
    DisposableEffect(publication) {
        fragmentManager.fragmentFactory =
            EpubNavigatorFactory(publication).createFragmentFactory(
                initialLocator = initialLocator,
                listener =
                    LinkListener(activity) { link, footnote -> currentOnLinkTap(link, footnote) },
                paginationListener = EndListener(publication) { page -> currentOnEndShown(page) }
            )
        fragmentManager.commitNow(allowStateLoss = true) {
            replace(containerId, EpubNavigatorFragment::class.java, null, FRAGMENT_TAG)
        }
        val fragment = fragmentManager.findFragmentByTag(FRAGMENT_TAG) as EpubNavigatorFragment

        // Los toques se ofrecen en orden: primero los bordes, que pasan página. Los
        // que no usan los bordes llegan al centro.
        fragment.addInputListener(
            PageTurnListener(
                pageTurner =
                    DirectionalNavigationAdapter(
                        navigator = fragment,
                        // Falso con "Quitar animaciones" activado en el celular.
                        animatedTransition = ValueAnimator.areAnimatorsEnabled()
                    ),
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
            fragment.currentLocator.collect { locator -> currentOnPageChanged(locator) }
        }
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

/**
 * Avisa cuando es el usuario quien pasa la página: tocando un borde, deslizando o con el
 * teclado. Así no se confunde con las páginas que pasa la voz.
 */
@OptIn(ExperimentalReadiumApi::class)
private class PageTurnListener(
    private val pageTurner: InputListener,
    private val onPageTurned: () -> Unit
) : InputListener {
    override fun onTap(event: TapEvent): Boolean =
        pageTurner.onTap(event).also { turned -> if (turned) onPageTurned() }

    override fun onKey(event: KeyEvent): Boolean =
        pageTurner.onKey(event).also { turned -> if (turned) onPageTurned() }

    override fun onDrag(event: DragEvent): Boolean {
        val sideways = abs(event.offset.x) > abs(event.offset.y)
        if (event.type == DragEvent.Type.End && sideways) onPageTurned()
        // El propio lector de Readium mueve la página con el dedo.
        return false
    }
}

/** Avisa cuando se ve la última página del libro, y con `null` cuando se ve otra. */
@OptIn(ExperimentalReadiumApi::class)
private class EndListener(
    private val publication: Publication,
    private val onEndShown: (page: Locator?) -> Unit
) : EpubNavigatorFragment.PaginationListener {
    // Las páginas se cuentan dentro de cada archivo interno del libro, desde 0.
    override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
        val file = publication.readingOrder.indexOfFirstWithHref(locator.href)
        val isEnd = file == publication.readingOrder.lastIndex && pageIndex >= totalPages - 1
        onEndShown(if (isEnd) locator else null)
    }
}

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
