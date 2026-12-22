package app.raccoontail.data.book

import android.content.Context
import app.raccoontail.data.database.RaccoonTailDatabase

/** Buscador de libros con las piezas de verdad y la base de datos de la prueba. */
fun testBookFinder(context: Context, database: RaccoonTailDatabase) =
    BookFinder(database, FileFingerprinter(context))
