package app.raccoontail.design.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.raccoontail.design.R

// Las letras del estante. El resto de la app usa la del sistema. Solo traen letras latinas:
// lo que esté en japonés se ve también con la del sistema.

/** Dela Gothic One: gruesa, para números y encabezados. */
val DisplayFont = FontFamily(Font(R.font.dela_gothic_one))

/** Zen Kaku Gothic New: para los títulos de las obras. */
val TitleFont = FontFamily(Font(R.font.zen_kaku_gothic_new_bold, FontWeight.Bold))

/** Encabezado de una parte de la pantalla: "Tu estante". */
val SectionStyle = TextStyle(fontFamily = DisplayFont, fontSize = 18.sp, lineHeight = 26.sp)

/** Título de una obra en el estante. */
val WorkTitleStyle =
    TextStyle(
        fontFamily = TitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 25.sp
    )
