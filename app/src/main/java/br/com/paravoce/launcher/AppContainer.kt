package br.com.paravoce.launcher

import android.content.Context
import br.com.paravoce.launcher.data.apps.AppsRepository
import br.com.paravoce.launcher.data.apps.PackageManagerAppsRepository
import br.com.paravoce.launcher.data.favoritos.DataStoreFavoritosRepository
import br.com.paravoce.launcher.data.favoritos.FavoritosRepository
import br.com.paravoce.launcher.data.jogos.CacheJogosRepository
import br.com.paravoce.launcher.data.jogos.FonteApiFootball
import br.com.paravoce.launcher.data.jogos.FonteFootballData
import br.com.paravoce.launcher.data.jogos.FonteJogos
import br.com.paravoce.launcher.data.jogos.JogosRepository
import br.com.paravoce.launcher.data.sistema.AtalhosSistema
import br.com.paravoce.launcher.data.titulos.TitulosRepository
import br.com.paravoce.launcher.data.titulos.TmdbTitulosRepository
import br.com.paravoce.launcher.data.transmissoes.JsonTransmissoesRepository
import br.com.paravoce.launcher.data.transmissoes.TransmissoesRepository
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Injeção de dependências manual. Tudo é criado sob demanda (lazy) para não pesar na abertura.
 * Para trocar uma fonte de dados, troque a implementação aqui.
 */
class AppContainer(private val context: Context) {

    val json: Json by lazy { Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true } }

    val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .cache(Cache(File(context.cacheDir, "http"), 5L * 1024 * 1024))
            .build()
    }

    val apps: AppsRepository by lazy { PackageManagerAppsRepository(context, json) }

    val favoritos: FavoritosRepository by lazy { DataStoreFavoritosRepository(context) }

    val atalhos: AtalhosSistema by lazy { AtalhosSistema(context) }

    val jogos: JogosRepository by lazy {
        CacheJogosRepository(fonteJogos(), File(context.filesDir, "jogos-cache.json"), json)
    }

    val titulos: TitulosRepository by lazy {
        TmdbTitulosRepository(BuildConfig.TMDB_API_KEY, { okHttp }, json, context.filesDir)
    }

    val transmissoes: TransmissoesRepository by lazy {
        JsonTransmissoesRepository(context, json, BuildConfig.TRANSMISSOES_URL, { okHttp })
    }

    private fun fonteJogos(): FonteJogos? {
        val chave = BuildConfig.FOOTBALL_API_KEY
        if (chave.isBlank()) return null
        return when (BuildConfig.FOOTBALL_API_PROVIDER.lowercase()) {
            "api-football", "api-sports" -> FonteApiFootball(chave, okHttp, json)
            else -> FonteFootballData(chave, okHttp, json)
        }
    }
}
