package app.raccoontail.design.theme

import androidx.compose.ui.graphics.Color

// Colores de marca del tema tinta, tal como están en
// docs/brand/colors/palette.json.

val TintaBackground = Color(0xFFE6ECF4)
val TintaCover = Color(0xFF3E5C8E)
val TintaSpine = Color(0xFF2C4470)
val TintaInk = Color(0xFF2B2F3E)

val TintaDarkBackground = Color(0xFF141A26)
val TintaDarkCover = Color(0xFF5B8DEB)
val TintaDarkSpine = Color(0xFF3A66C2)
val TintaDarkInk = Color(0xFF2B3350)

/** Crema de las páginas del logo; igual en claro y en oscuro. */
val Paper = Color(0xFFF7F2EA)

/** Páginas traseras del logo; igual en claro y en oscuro. */
val PageBack = Color(0xFFE3D3BE)

// La tabla del estante: la cara de arriba y el canto.
internal val BoardEdge = Color(0xFFBFA988)
internal val DarkBoard = Color(0xFF4A4250)
internal val DarkBoardEdge = Color(0xFF2F2A38)

// Tonos intermedios que la paleta no trae y Material 3 necesita (tarjetas,
// textos secundarios). Salen de mezclar los colores de marca.

internal val TintaSurfaceContainer = Color(0xFFDAE2EE)
internal val TintaSecondaryContainer = Color(0xFFC5D3EA)
internal val TintaOnSurfaceVariant = Color(0xFF4A5164)
internal val TintaOutline = Color(0xFF767D90)

/** Ocre para lo que hay que comprobar, sobre fondo claro y sobre fondo oscuro. */
internal val Ochre = Color(0xFF7A5200)
internal val DarkOchre = Color(0xFFE3C27A)

internal val TintaDarkSurfaceContainer = Color(0xFF1D2433)
internal val TintaDarkOnSurfaceVariant = Color(0xFFB4BCCF)
internal val TintaDarkOutline = Color(0xFF8A93A8)

/** Un color 0xRRGGBB, sin transparencia. */
fun rgb(color: Int): Color = Color(0xFF000000 or color.toLong())
