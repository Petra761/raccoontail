package app.raccoontail.data.database

import androidx.room.TypeConverter
import kotlin.time.Instant

/** SQLite no tiene fechas: se guardan como milisegundos desde 1970. */
internal class Converters {
    @TypeConverter
    fun toMilliseconds(instant: Instant?): Long? = instant?.toEpochMilliseconds()

    @TypeConverter
    fun toInstant(milliseconds: Long?): Instant? = milliseconds?.let(Instant::fromEpochMilliseconds)
}
