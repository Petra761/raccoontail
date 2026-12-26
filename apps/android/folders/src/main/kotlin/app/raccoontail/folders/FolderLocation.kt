package app.raccoontail.folders

import android.provider.DocumentsContract
import androidx.core.net.toUri

// Android identifica cada carpeta con un texto que solo entiende la app de archivos que la
// guarda. El del almacenamiento del celular y las tarjetas es "volumen:ruta", por ejemplo
// "primary:Libros/Makeine". De las demás apps no se puede deducir la ruta.

private const val DEVICE_STORAGE = "com.android.externalstorage.documents"

/** Ruta legible de la carpeta, o `null` si no se puede saber. */
fun folderPath(treeUri: String): String? {
    val uri = treeUri.toUri()
    if (uri.authority != DEVICE_STORAGE) return null
    return DocumentsContract.getTreeDocumentId(uri).substringAfter(':').ifEmpty { null }
}

/** Dice si la carpeta [outerTreeUri] es [innerTreeUri] o la tiene dentro. */
internal fun contains(outerTreeUri: String, innerTreeUri: String): Boolean {
    if (outerTreeUri == innerTreeUri) return true
    val outer = outerTreeUri.toUri()
    val inner = innerTreeUri.toUri()
    if (outer.authority != DEVICE_STORAGE || inner.authority != DEVICE_STORAGE) return false

    val outerId = DocumentsContract.getTreeDocumentId(outer)
    val innerId = DocumentsContract.getTreeDocumentId(inner)
    // La raíz de una tarjeta termina en ":" y no lleva barra antes de lo que contiene.
    val prefix = if (outerId.endsWith(':')) outerId else "$outerId/"
    return innerId == outerId || innerId.startsWith(prefix)
}
