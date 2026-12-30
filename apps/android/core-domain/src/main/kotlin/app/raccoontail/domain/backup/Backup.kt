package app.raccoontail.domain.backup

import kotlin.time.Instant
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Versión del formato del respaldo. Se sube solo si una app anterior lo entendería mal: un dato
 * nuevo que se puede ignorar no la cambia.
 */
const val BACKUP_FORMAT = 1

/**
 * Lo que lleva un archivo de respaldo, además de las portadas. Se guarda como texto JSON con
 * los nombres de estas propiedades: cambiar uno obliga a subir [BACKUP_FORMAT].
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Backup(
    @EncodeDefault val format: Int = BACKUP_FORMAT,
    val createdAt: Instant,
    val library: Library,
    val settings: BackupSettings = BackupSettings()
)

/**
 * Los ajustes de la app. Los que son una opción de una lista van con su nombre: si la app que
 * lee el respaldo ya no la tiene, la ignora. `null` es "sin elegir".
 */
@Serializable
data class BackupSettings(
    val font: String? = null,
    val fontSize: Int? = null,
    val lineHeight: Float? = null,
    val margins: Int? = null,
    val pageBackground: String? = null,
    val scroll: Boolean? = null,
    val voiceSpeed: Float? = null,
    val shelfView: String? = null,
    val shelfOrder: String? = null,
    val showSpines: Boolean? = null
)
