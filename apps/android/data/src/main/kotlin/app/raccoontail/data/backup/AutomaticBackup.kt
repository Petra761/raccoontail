package app.raccoontail.data.backup

import android.content.Context
import android.database.SQLException
import app.raccoontail.domain.backup.Backup
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Android no copia nada si la app pasa de 25 MB. Se deja sitio para los datos. */
private const val MAX_IMAGE_BYTES = 20_000_000L

/**
 * El respaldo que Android copia en la cuenta de Google del usuario. La app lo deja escrito en
 * una carpeta propia, y Android copia esa carpeta y nada más: así lo dice
 * `res/xml/data_extraction_rules.xml`.
 *
 * Al reinstalar la app, Android devuelve la carpeta antes de abrirla por primera vez. Para
 * saberlo se guarda aparte una nota de lo último que escribió esta instalación, en un sitio que
 * Android nunca copia: un respaldo sin su nota viene de otra instalación.
 */
@Singleton
class AutomaticBackup @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val backups: BackupRepository,
    private val archive: BackupArchive
) {
    private val file get() = File(context.filesDir, "auto-backup/raccoontail.zip")
    private val note get() = File(context.noBackupFilesDir, "auto-backup-note")

    // Recuperar y escribir usan el mismo archivo.
    private val mutex = Mutex()

    private val _isRestoring = MutableStateFlow(isFromAnotherInstall())

    /** Falta sumar lo que devolvió Android. Hasta entonces la biblioteca parece vacía. */
    val isRestoring: StateFlow<Boolean> = _isRestoring.asStateFlow()

    private fun isFromAnotherInstall() = file.exists() && !note.exists()

    /** Suma lo que devolvió Android, si esta es la primera vez que se abre la app. */
    suspend fun restore() = mutex.withLock { restoreIfNeeded() }

    private suspend fun restoreIfNeeded() {
        try {
            if (!isFromAnotherInstall()) return
            val result = archive.read { file.inputStream() }
            // Ahora no se pudo abrir: se intenta la próxima vez.
            if (result == BackupReadResult.Unreadable) return
            if (result is BackupReadResult.Read) backups.add(result.backup, withSettings = true)
            withContext(Dispatchers.IO) { note.writeText("") }
        } catch (_: IOException) {
            // El celular sin espacio, por ejemplo. Sigue sin nota: se intenta la próxima vez.
        } catch (_: SQLException) {
            // Lo mismo.
        } finally {
            _isRestoring.value = false
        }
    }

    /** Deja escrito el respaldo de ahora, si algo cambió desde el anterior. */
    suspend fun write() = mutex.withLock {
        restoreIfNeeded()
        // Lo que no se pudo recuperar no se pisa.
        if (isFromAnotherInstall()) return@withLock

        val backup = backups.current()
        // Tampoco se cambia una copia con libros por una vacía.
        if (backup.library.series.isEmpty() && backup.library.looseFiles.isEmpty()) return@withLock
        withContext(Dispatchers.IO) {
            val contents = backup.fingerprint()
            if (file.exists() && note.exists() && note.readText() == contents) return@withContext
            file.parentFile?.mkdirs()
            // Primero en otro sitio: Android puede copiar la carpeta en cualquier momento.
            val temporary = File(context.cacheDir, "auto-backup.zip")
            archive.write(backup, temporary.outputStream(), MAX_IMAGE_BYTES)
            // Vacía hasta que el archivo esté en su sitio: si algo falla, se escribe otra vez.
            note.writeText("")
            if (!temporary.renameTo(file)) throw IOException("No se pudo guardar el respaldo")
            note.writeText(contents)
        }
    }

    /** Dos respaldos con lo mismo tienen la misma, aunque se hagan a distinta hora. */
    private fun Backup.fingerprint(): String = MessageDigest
        .getInstance("SHA-256")
        .digest(archive.textOf(copy(createdAt = Instant.DISTANT_PAST)).toByteArray())
        .toHexString()
}
