package br.com.paravoce.launcher.data.titulos

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.File
import java.io.IOException

@Serializable
enum class TipoTitulo(val caminho: String) { FILME("movie"), SERIE("tv") }

@Serializable
data class Titulo(
    val id: Long,
    val tipo: TipoTitulo,
    val nome: String,
    val ano: String? = null,
    val posterUrl: String? = null,
)

data class ResultadoTitulos(val titulos: List<Titulo>, val atualizadoEmMs: Long?, val aviso: String? = null)

/** Serviço de streaming onde um título está disponível no Brasil. */
data class Provedor(val nome: String)

interface TitulosRepository {
    /** false quando não há TMDB_API_KEY: a tela mostra como configurar. */
    val configurado: Boolean

    /** Títulos em alta no Brasil e disponíveis em streaming (cache de 6 h; offline usa o último). */
    suspend fun emAlta(tipo: TipoTitulo, agoraMs: Long = System.currentTimeMillis()): ResultadoTitulos

    /** Onde assistir no Brasil (assinatura primeiro, depois grátis/com anúncios). */
    suspend fun ondeAssistir(titulo: Titulo): List<Provedor>
}

class TitulosException(mensagem: String) : Exception(mensagem)

/**
 * TMDB (themoviedb.org), API v3. "Em alta no Brasil" = /discover ordenado por popularidade e
 * filtrado por disponibilidade em streaming no Brasil (watch_region=BR), para que o clique
 * sempre tenha um app para abrir. Aceita a chave v3 (32 caracteres) ou o token v4 ("eyJ...").
 */
class TmdbTitulosRepository(
    private val chave: String,
    private val cliente: () -> OkHttpClient,
    private val json: Json,
    private val pastaCache: File,
) : TitulosRepository {

    override val configurado = chave.isNotBlank()

    private val api: TmdbApi by lazy {
        val comChave = cliente().newBuilder().addInterceptor { cadeia ->
            val pedido = cadeia.request()
            val novo = if (chave.startsWith("eyJ")) {
                pedido.newBuilder().header("Authorization", "Bearer $chave").build()
            } else {
                pedido.newBuilder().url(pedido.url.newBuilder().addQueryParameter("api_key", chave).build()).build()
            }
            cadeia.proceed(novo)
        }.build()
        Retrofit.Builder()
            .baseUrl("https://api.themoviedb.org/")
            .client(comChave)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApi::class.java)
    }

    private val mutex = Mutex()

    override suspend fun emAlta(tipo: TipoTitulo, agoraMs: Long): ResultadoTitulos = mutex.withLock {
        val arquivo = File(pastaCache, "titulos-${tipo.caminho}.json")
        val cache = lerCache(arquivo)
        if (cache != null && agoraMs - cache.salvoEmMs in 0 until VALIDADE_MS) {
            return@withLock ResultadoTitulos(cache.titulos, cache.salvoEmMs)
        }
        try {
            val pagina = chamar { if (tipo == TipoTitulo.FILME) api.filmes() else api.series() }
            val titulos = pagina.results.mapNotNull { it.paraTitulo(tipo) }
            salvarCache(arquivo, CacheTitulos(agoraMs, titulos))
            ResultadoTitulos(titulos, agoraMs)
        } catch (e: TitulosException) {
            Log.w(TAG, "TMDB falhou: ${e.message}")
            if (cache != null) ResultadoTitulos(cache.titulos, cache.salvoEmMs, aviso = e.message)
            else throw e
        }
    }

    override suspend fun ondeAssistir(titulo: Titulo): List<Provedor> {
        val br = chamar { api.provedores(titulo.tipo.caminho, titulo.id) }.results["BR"] ?: return emptyList()
        return provedoresOrdenados(br)
    }

    private suspend fun <T> chamar(bloco: suspend () -> T): T = try {
        bloco()
    } catch (e: HttpException) {
        throw TitulosException(if (e.code() == 401) "chave da TMDB recusada (HTTP 401)" else "TMDB respondeu HTTP ${e.code()}")
    } catch (e: IOException) {
        throw TitulosException("sem conexão com a TMDB")
    }

    private fun lerCache(arquivo: File): CacheTitulos? = try {
        if (arquivo.exists()) json.decodeFromString<CacheTitulos>(arquivo.readText()) else null
    } catch (e: Exception) {
        null
    }

    private suspend fun salvarCache(arquivo: File, cache: CacheTitulos) = withContext(Dispatchers.IO) {
        try {
            val tmp = File(arquivo.path + ".tmp")
            tmp.writeText(json.encodeToString(CacheTitulos.serializer(), cache))
            tmp.renameTo(arquivo)
        } catch (e: Exception) {
            Log.w(TAG, "Não salvou cache de títulos: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "ParaVoce/Titulos"
        const val VALIDADE_MS = 6 * 60 * 60_000L
    }
}

@Serializable
internal data class CacheTitulos(val salvoEmMs: Long, val titulos: List<Titulo>)

internal interface TmdbApi {
    @GET("3/discover/movie")
    suspend fun filmes(
        @Query("language") idioma: String = "pt-BR",
        @Query("region") regiao: String = "BR",
        @Query("watch_region") regiaoStreaming: String = "BR",
        @Query("with_watch_monetization_types") tipos: String = "flatrate|free|ads",
        @Query("sort_by") ordem: String = "popularity.desc",
        @Query("include_adult") adulto: Boolean = false,
    ): TmdbPagina

    @GET("3/discover/tv")
    suspend fun series(
        @Query("language") idioma: String = "pt-BR",
        @Query("watch_region") regiaoStreaming: String = "BR",
        @Query("with_watch_monetization_types") tipos: String = "flatrate|free|ads",
        @Query("sort_by") ordem: String = "popularity.desc",
        @Query("include_adult") adulto: Boolean = false,
    ): TmdbPagina

    @GET("3/{tipo}/{id}/watch/providers")
    suspend fun provedores(@Path("tipo") tipo: String, @Path("id") id: Long): TmdbProvedores
}

@Serializable
internal data class TmdbPagina(val results: List<TmdbItem> = emptyList())

@Serializable
internal data class TmdbItem(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("release_date") val dataFilme: String? = null,
    @SerialName("first_air_date") val dataSerie: String? = null,
)

@Serializable
internal data class TmdbProvedores(val results: Map<String, TmdbPais> = emptyMap())

@Serializable
internal data class TmdbPais(
    val flatrate: List<TmdbProvedor> = emptyList(),
    val free: List<TmdbProvedor> = emptyList(),
    val ads: List<TmdbProvedor> = emptyList(),
)

@Serializable
internal data class TmdbProvedor(
    @SerialName("provider_name") val nome: String,
    @SerialName("display_priority") val prioridade: Int = 999,
)

internal fun TmdbItem.paraTitulo(tipo: TipoTitulo): Titulo? {
    val nome = (title ?: name)?.trim().orEmpty()
    if (nome.isEmpty()) return null
    return Titulo(
        id = id,
        tipo = tipo,
        nome = nome,
        ano = (dataFilme ?: dataSerie)?.take(4)?.takeIf { it.length == 4 },
        posterUrl = posterPath?.let { "https://image.tmdb.org/t/p/w185$it" },
    )
}

internal fun provedoresOrdenados(pais: TmdbPais): List<Provedor> =
    (pais.flatrate.sortedBy { it.prioridade } + pais.free.sortedBy { it.prioridade } + pais.ads.sortedBy { it.prioridade })
        .map { Provedor(it.nome) }
        .distinctBy { it.nome }
