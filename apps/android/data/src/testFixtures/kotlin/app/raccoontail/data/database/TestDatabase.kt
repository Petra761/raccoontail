package app.raccoontail.data.database

import android.content.Context
import androidx.room.Room

/** Base de datos vacía que solo existe en memoria, para probar sin dejar archivos. */
fun testDatabase(context: Context): RaccoonTailDatabase =
    Room.inMemoryDatabaseBuilder(context, RaccoonTailDatabase::class.java).build()
