package app.raccoontail.data.book

import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Un EPUB es un zip con páginas web dentro. Se crea aquí, a la vista, en vez de
// guardar un archivo binario en el repositorio.

private const val CONTAINER = """<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>"""

private fun packageFile(details: String, hasCover: Boolean) = """<?xml version="1.0"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="id">raccoontail-prueba</dc:identifier>
    $details
  </metadata>
  <manifest>
    ${if (hasCover) COVER_ITEM else ""}
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="cap1" href="cap1.xhtml" media-type="application/xhtml+xml"/>
    <item id="cap2" href="cap2.xhtml" media-type="application/xhtml+xml"/>
    <item id="notas" href="notas.xhtml" media-type="application/xhtml+xml"/>
  </manifest>
  <spine>
    <itemref idref="cap1"/>
    <itemref idref="cap2"/>
    <itemref idref="notas"/>
  </spine>
</package>"""

private const val COVER_ITEM =
    """<item id="cover" href="cover.png" media-type="image/png" properties="cover-image"/>"""

private const val DEFAULT_DETAILS =
    "<dc:title>Libro de prueba</dc:title><dc:language>es</dc:language>"

private const val NAV = """<?xml version="1.0"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
  <head><title>Índice</title></head>
  <body>
    <nav epub:type="toc">
      <ol>
        <li><a href="cap1.xhtml">Capítulo 1</a></li>
        <li><a href="cap2.xhtml">Capítulo 2</a></li>
      </ol>
    </nav>
  </body>
</html>"""

/** Notas al final, armadas como en los EPUB de fans: cada una enlaza a su llamada. */
private const val NOTES = """<?xml version="1.0"?>
<html xmlns="http://www.w3.org/1999/xhtml">
  <head><title>Notas</title></head>
  <body>
    <h2 id="titulo">Notas</h2>
    <div><p><a href="cap1.xhtml#rf1" id="nt1"><sup>[1]</sup> Nota del traductor.</a></p></div>
    <ol>
      <li id="nt2"><p>Segunda nota.</p><p>Con dos párrafos. <a href="cap1.xhtml#rf2">↩</a></p></li>
    </ol>
  </body>
</html>"""

/** Un capítulo con [body] en lugar del texto de siempre. */
fun testChapter(body: String): ByteArray = """<?xml version="1.0"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:xlink="http://www.w3.org/1999/xlink">
  <head><title>Capítulo</title></head>
  <body>$body</body>
</html>""".toByteArray()

private fun chapter(title: String) = """<?xml version="1.0"?>
<html xmlns="http://www.w3.org/1999/xhtml">
  <head><title>$title</title></head>
  <body><h1>$title</h1><p>Había una vez un mapache<a href="notas.xhtml#nt1" id="rf1">1</a>
  con cola<a href="notas.xhtml#nt2" id="rf2">2</a>.</p></body>
</html>"""

/**
 * Escribe en [file] un EPUB válido de dos capítulos.
 *
 * @param details los datos del libro, tal como van en su archivo `content.opf`.
 * @param cover imagen PNG de la portada, o `null` si no tiene.
 * @param replacing archivos internos que se agregan, o que sustituyen al del mismo nombre.
 */
fun writeTestEpub(
    file: File,
    details: String = DEFAULT_DETAILS,
    cover: ByteArray? = null,
    replacing: Map<String, ByteArray> = emptyMap()
) {
    ZipOutputStream(file.outputStream()).use { zip ->
        // La norma pide que mimetype vaya primero y sin comprimir.
        val mimetype = "application/epub+zip".toByteArray()
        zip.putNextEntry(
            ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimetype.size.toLong()
                crc = CRC32().apply { update(mimetype) }.value
            }
        )
        zip.write(mimetype)

        val files =
            mapOf(
                "META-INF/container.xml" to CONTAINER,
                "content.opf" to packageFile(details, hasCover = cover != null),
                "nav.xhtml" to NAV,
                "cap1.xhtml" to chapter("Capítulo 1"),
                "cap2.xhtml" to chapter("Capítulo 2"),
                "notas.xhtml" to NOTES
            ).mapValues { (_, content) -> content.toByteArray() }
        (files + replacing).forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content)
        }
        if (cover != null) {
            zip.putNextEntry(ZipEntry("cover.png"))
            zip.write(cover)
        }
    }
}

/** Datos de un tomo de una serie, escritos como en los EPUB reales del usuario. */
fun volumeDetails(
    title: String,
    series: String,
    volumeNumber: String,
    language: String = "es"
): String = """
    <dc:title>$title</dc:title>
    <dc:language>$language</dc:language>
    <dc:type>Novela Ligera</dc:type>
    <dc:creator id="autor">Takibi Amamori</dc:creator>
    <meta property="role" refines="#autor" scheme="marc:relators">aut</meta>
    <dc:creator id="ilustra">Imigimuru</dc:creator>
    <meta property="role" refines="#ilustra" scheme="marc:relators">ill</meta>
    <meta id="serie" property="belongs-to-collection">$series</meta>
    <meta property="collection-type" refines="#serie">set</meta>
    <meta property="group-position" refines="#serie">$volumeNumber</meta>
"""
