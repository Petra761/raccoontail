package app.raccoontail.ui.components

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlin.time.Instant

/** Fecha y hora como se dicen: "hoy, 9:40" o "ayer, 9:40". */
@Composable
fun relativeTime(instant: Instant): String = DateUtils
    .getRelativeDateTimeString(
        LocalContext.current,
        instant.toEpochMilliseconds(),
        DateUtils.DAY_IN_MILLIS,
        DateUtils.WEEK_IN_MILLIS,
        0
    ).toString()

/** Fecha y hora completas: "20 de diciembre de 2026, 21:15". */
@Composable
fun fullTime(instant: Instant): String = DateUtils.formatDateTime(
    LocalContext.current,
    instant.toEpochMilliseconds(),
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_SHOW_TIME
)
