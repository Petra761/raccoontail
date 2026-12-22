package app.raccoontail.data.book

import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

/**
 * Punto de un libro guardado como texto JSON de Readium. Si no se entiende devuelve
 * `null`, y el libro se abre desde el principio.
 */
fun String.toLocator(): Locator? = runCatching { Locator.fromJSON(JSONObject(this)) }.getOrNull()
