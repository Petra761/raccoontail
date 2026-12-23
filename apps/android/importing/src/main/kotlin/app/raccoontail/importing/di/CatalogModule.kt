package app.raccoontail.importing.di

import android.content.Context
import app.raccoontail.catalog.Catalog
import app.raccoontail.catalog.catalogClient
import app.raccoontail.catalog.catalogs as allCatalogs
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import javax.inject.Singleton

private const val HOME_PAGE = "https://github.com/Petra761/raccoontail"

/** Los catálogos en línea y la conexión que comparten. */
@Module
@InstallIn(SingletonComponent::class)
internal object CatalogModule {
    /** Los catálogos piden saber qué app les pregunta y dónde encontrar a sus autores. */
    @Provides
    @Singleton
    fun httpClient(@ApplicationContext context: Context): HttpClient {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        return catalogClient(OkHttp.create(), "RaccoonTail/$version (+$HOME_PAGE)")
    }

    // Una sola lista: cada catálogo recuerda cuándo se le preguntó por última vez.
    @Provides
    @Singleton
    fun catalogs(client: HttpClient): List<Catalog> = allCatalogs(client)
}
