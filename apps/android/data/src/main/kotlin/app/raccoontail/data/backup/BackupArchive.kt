package app.raccoontail.data.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.backup.BACKUP_FORMAT
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.Library
import app.raccoontail.domain.backup.LibraryCover
import app.raccoontail.domain.backup.LibraryVolume
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val DATA = "respaldo.json"
private const val COVERS = "portadas/"

/** Con este ancho se reconoce en el estante. La portada completa vuelve con el archivo. */
private const val THUMBNAIL_WIDTH = 240
private const val JPEG_QUALITY = 85

// Un respaldo puede venir de cualquier parte: sin límites, uno preparado para hacer daño
// llenaría el celular. Los de verdad quedan muy por debajo.
private const val MAX_DATA_BYTES = 100_000_000
private const val MAX_IMAGE_BYTES = 5_000_000
private const val MAX_IMAGES = 20_000
private val IMAGE_NAME = Regex("""portadas/(\d{1,18}\.jpg)""")

sealed interface BackupReadResult {
    /** [backup] está entero. Sus portadas quedan en una carpeta temporal. */
    data class Read(val backup: Backup) : BackupReadResult

    /** No lo hizo la app o está dañado. */
    data object NotABackup : BackupReadResult

    /** Es de una versión más nueva de la app. */
    data object TooNew : BackupReadResult

    /** No se pudo abrir el archivo. */
    data object Unreadable : BackupReadResult
}

/** Lee y escribe el archivo de respaldo: un zip con los datos en JSON y las portadas. */
class BackupArchive @Inject constructor(@param:ApplicationContext private val context: Context) {
    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        // Para que se pueda leer al abrirlo en la PC.
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    /** El texto de [backup]. Sirve también para saber si cambió algo desde el anterior. */
    fun textOf(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /**
     * Escribe [backup] en [output] y lo cierra.
     *
     * @param maxImageBytes cuánto pueden pesar las portadas. Van las que quepan: primero las que
     *   eligió el usuario, que no se recuperan solas, y luego las de lo último que se leyó.
     */
    suspend fun write(backup: Backup, output: OutputStream, maxImageBytes: Long? = null) =
        withContext(Dispatchers.IO) {
            ZipOutputStream(output.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(DATA))
                zip.write(textOf(backup).toByteArray())
                var bytesLeft = maxImageBytes ?: Long.MAX_VALUE
                for (cover in backup.library.coversByImportance()) {
                    val image = imageOf(cover) ?: continue
                    bytesLeft -= image.length()
                    if (bytesLeft < 0) break
                    zip.putNextEntry(ZipEntry(COVERS + cover.image))
                    image.inputStream().use { it.copyTo(zip) }
                }
            }
        }

    private fun Library.coversByImportance(): List<LibraryCover> = volumes
        .sortedWith(
            compareByDescending<LibraryVolume> { it.cover?.source == CoverSource.USER }
                .thenByDescending { it.lastReadAt ?: Instant.DISTANT_PAST }
                .thenByDescending { it.addedAt }
        ).mapNotNull { it.cover }

    private val LibraryVolume.lastReadAt get() = files.mapNotNull {
        it.progress?.updatedAt
    }.maxOrNull()

    /** La imagen que va en el respaldo, o `null` si ya no está. */
    private fun imageOf(cover: LibraryCover): File? {
        val original = cover.path?.let(::File)?.takeIf { it.exists() } ?: return null
        return if (cover.source == CoverSource.USER) original else thumbnailOf(original)
    }

    /** Se guarda para la próxima vez: reducir cientos de portadas tarda. */
    private fun thumbnailOf(original: File): File? {
        val name = "${original.nameWithoutExtension}-${original.lastModified()}.jpg"
        val thumbnail = File(File(context.cacheDir, "backup-thumbnails").apply { mkdirs() }, name)
        if (thumbnail.exists()) return thumbnail

        val image = BitmapFactory.decodeFile(original.path) ?: return null
        // La de un respaldo anterior ya es así de pequeña.
        if (image.width <= THUMBNAIL_WIDTH) return original
        val height = image.height * THUMBNAIL_WIDTH / image.width
        val temporary = File.createTempFile("thumbnail", null, context.cacheDir)
        temporary.outputStream().use {
            image
                .scale(THUMBNAIL_WIDTH, height.coerceAtLeast(1))
                .compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
        }
        temporary.renameTo(thumbnail)
        return thumbnail
    }

    /** Lee el respaldo entero antes de dar nada por bueno. */
    suspend fun read(open: () -> InputStream?): BackupReadResult = withContext(Dispatchers.IO) {
        try {
            // Las portadas del respaldo que se leyó antes ya no hacen falta.
            val folder = File(context.cacheDir, "backup-covers")
            folder.deleteRecursively()
            val images = File(folder, "${UUID.randomUUID()}").apply { mkdirs() }
            open()?.use { read(it, images) } ?: BackupReadResult.Unreadable
        } catch (_: IOException) {
            BackupReadResult.Unreadable
        } catch (_: SecurityException) {
            BackupReadResult.Unreadable
        }
    }

    private fun read(input: InputStream, images: File): BackupReadResult {
        var data: ByteArray? = null
        var imageCount = 0
        try {
            val zip = ZipInputStream(input.buffered())
            while (true) {
                val entry = zip.nextEntry ?: break
                val image = IMAGE_NAME.matchEntire(entry.name)?.groupValues?.get(1)
                if (entry.name == DATA) {
                    data = zip.readAtMost(MAX_DATA_BYTES) ?: return BackupReadResult.NotABackup
                } else if (image != null && ++imageCount <= MAX_IMAGES) {
                    val bytes = zip.readAtMost(MAX_IMAGE_BYTES)
                    if (bytes != null && bytes.isImage()) File(images, image).writeBytes(bytes)
                }
            }
        } catch (_: ZipException) {
            return BackupReadResult.NotABackup
        } catch (_: EOFException) {
            // Se cortó a la mitad.
            return BackupReadResult.NotABackup
        } catch (_: IllegalArgumentException) {
            // Un nombre con letras que no se entienden.
            return BackupReadResult.NotABackup
        }
        return data?.let { parse(it.decodeToString(), images) } ?: BackupReadResult.NotABackup
    }

    private fun parse(text: String, images: File): BackupReadResult = try {
        // Primero solo la versión: el resto de uno más nuevo puede no entenderse.
        if (json.decodeFromString(Header.serializer(), text).format > BACKUP_FORMAT) {
            BackupReadResult.TooNew
        } else {
            val backup = json.decodeFromString(Backup.serializer(), text)
            BackupReadResult.Read(backup.copy(library = backup.library.withImages(images)))
        }
    } catch (_: SerializationException) {
        BackupReadResult.NotABackup
    } catch (_: IllegalArgumentException) {
        BackupReadResult.NotABackup
    }

    /**
     * Dice dónde quedó cada portada. De las que no venían queda el origen, para ponerlas cuando
     * aparezca el archivo. Una que eligió el usuario ya no existe: su tomo vuelve a la del
     * archivo.
     */
    private fun Library.withImages(folder: File) = copy(
        series =
            series.map { one ->
                one.copy(
                    volumes =
                        one.volumes.map { volume ->
                            volume.copy(cover = volume.cover?.withImage(folder))
                        }
                )
            }
    )

    private fun LibraryCover.withImage(folder: File): LibraryCover {
        val file =
            image
                .takeIf { IMAGE_NAME.matches(COVERS + it) }
                ?.let { File(folder, it) }
                ?.takeIf { it.exists() }
        return when {
            file != null -> copy(path = file.path)
            source == CoverSource.USER -> copy(source = CoverSource.FILE, chosenAt = null)
            else -> this
        }
    }

    /** Es `null` si pesa más que [limit]. */
    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return bytes.toByteArray()
            if (bytes.size() + count > limit) return null
            bytes.write(buffer, 0, count)
        }
    }

    private fun ByteArray.isImage(): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(this, 0, size, options)
        return options.outWidth > 0
    }

    @Serializable
    private class Header(val format: Int)
}
