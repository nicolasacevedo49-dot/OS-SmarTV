package br.com.paravoce.launcher.data.jogos

import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import okhttp3.MediaType.Companion.toMediaType
import java.io.IOException
import java.time.Instant

/**
 * football-data.org (v4). Plano gratuito: 10 req/min, mas só cobre o Brasileirão Série A
 * (Copa do Brasil, Libertadores e Sul-Americana exigem plano pago). Ver DECISIONS.md.
 */
class FonteFootballData(
    private val chave: String,
    cliente: OkHttpClient,
    json: Json,
    private val idTime: Long = ID_SAO_PAULO,
) : FonteJogos {

    override val nome = "football-data.org"
    override val intervaloAoVivoMs = 60_000L

    private val api: FootballDataApi = Retrofit.Builder()
        .baseUrl("https://api.football-data.org/")
        .client(cliente)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(FootballDataApi::class.java)

    override suspend fun buscarJogos(agoraMs: Long): List<Jogo> {
        val hoje = dataLocal(agoraMs)
        var tentativa = 0
        while (true) {
            try {
                val resposta = api.partidas(chave, idTime, hoje.minusDays(1).toString(), hoje.plusDays(DIAS_A_FRENTE).toString())
                return resposta.matches.map { it.paraJogo() }
            } catch (e: HttpException) {
                // Com esta chave a API responde 400 "Your API token is invalid" de forma intermitente
                // (a mesma consulta alterna 200/400; medido em 24/10/2026: ~50% das vezes). Tentar de novo resolve.
                if ((e.code() == 400 || e.code() >= 500) && ++tentativa < TENTATIVAS) {
                    delay(1_000L * tentativa)
                    continue
                }
                throw FonteJogosException(
                    when (e.code()) {
                        400, 401, 403 -> "chave da API recusada pela football-data.org (HTTP ${e.code()})"
                        429 -> "limite de requisições da football-data.org atingido"
                        else -> "football-data.org respondeu HTTP ${e.code()}"
                    }
                )
            } catch (e: IOException) {
                throw FonteJogosException("sem conexão com a football-data.org")
            }
        }
    }

    companion object {
        const val ID_SAO_PAULO = 1776L
        /** Janela de busca: cobre com folga os próximos 3 jogos. */
        const val DIAS_A_FRENTE = 45L
        private const val TENTATIVAS = 5
    }
}

internal interface FootballDataApi {
    @GET("v4/teams/{id}/matches")
    suspend fun partidas(
        @Header("X-Auth-Token") chave: String,
        @Path("id") idTime: Long,
        @Query("dateFrom") de: String,
        @Query("dateTo") ate: String,
    ): FdRespostaPartidas
}

@Serializable
internal data class FdRespostaPartidas(val matches: List<FdPartida> = emptyList())

@Serializable
internal data class FdPartida(
    val id: Long,
    val utcDate: String,
    val status: String,
    val competition: FdCompeticao? = null,
    val homeTeam: FdTime,
    val awayTeam: FdTime,
    val score: FdPlacar? = null,
)

@Serializable
internal data class FdCompeticao(val name: String? = null, val code: String? = null)

@Serializable
internal data class FdTime(
    val id: Long? = null,
    val name: String? = null,
    val shortName: String? = null,
    val tla: String? = null,
    val crest: String? = null,
)

@Serializable
internal data class FdPlacar(val fullTime: FdGols? = null)

@Serializable
internal data class FdGols(val home: Int? = null, val away: Int? = null)

internal fun FdPartida.paraJogo() = Jogo(
    id = id,
    inicioEpochMs = Instant.parse(utcDate).toEpochMilli(),
    mandante = homeTeam.paraTime(),
    visitante = awayTeam.paraTime(),
    competicao = nomeCompeticao(competition?.code, competition?.name),
    status = when (status) {
        "IN_PLAY", "LIVE" -> StatusJogo.AO_VIVO
        "PAUSED" -> StatusJogo.INTERVALO
        "FINISHED", "AWARDED" -> StatusJogo.ENCERRADO
        "POSTPONED", "SUSPENDED" -> StatusJogo.ADIADO
        "CANCELLED" -> StatusJogo.CANCELADO
        else -> StatusJogo.AGENDADO // SCHEDULED, TIMED
    },
    golsMandante = score?.fullTime?.home,
    golsVisitante = score?.fullTime?.away,
)

private fun FdTime.paraTime() = Time(
    id = id ?: 0,
    nome = (shortName ?: name ?: "A definir").let(::nomeTime),
    escudoUrl = crest,
    sigla = if (tla == "PAU") "SAO" else tla.orEmpty(), // a API usa "PAU" para o São Paulo
)

/** Nomes de competição como o torcedor fala ("Serie A" na API-Football é o Brasileirão para o SPFC). */
internal fun nomeCompeticao(codigo: String?, nome: String?): String {
    val n = nome.orEmpty()
    return when {
        codigo == "BSA" || n.contains("Série A", true) || n.equals("Serie A", true) -> "Brasileirão"
        codigo == "CLI" || n.contains("Libertadores", true) -> "Libertadores"
        codigo == "CDB" || n.contains("Copa do Brasil", true) -> "Copa do Brasil"
        codigo == "CS" || n.contains("Sudamericana", true) -> "Sul-Americana"
        n.contains("Paulista", true) -> "Paulistão"
        n.isBlank() -> "Futebol"
        else -> n
    }
}

/** Ajustes de nomes que as APIs escrevem de forma diferente da usual. */
internal fun nomeTime(nome: String): String = when (nome) {
    "São Paulo FC", "Sao Paulo" -> "São Paulo"
    "Paranaense", "CA Paranaense" -> "Athletico-PR"
    "Clube do Remo" -> "Remo"
    else -> nome.removeSuffix(" FC").removeSuffix(" EC").trim()
}
