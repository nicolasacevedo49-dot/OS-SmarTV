package br.com.paravoce.launcher.data.jogos

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.io.IOException
import java.text.Normalizer
import java.time.OffsetDateTime

/**
 * API-Football (api-sports.io, v3). Cobre todas as competições do SPFC, mas o plano gratuito
 * tem 100 requisições/dia — por isso a atualização ao vivo aqui é a cada 3 minutos.
 * Ative com FOOTBALL_API_PROVIDER=api-football no local.properties. Ver DECISIONS.md.
 */
class FonteApiFootball(
    private val chave: String,
    cliente: OkHttpClient,
    json: Json,
    private val idTime: Long = ID_SAO_PAULO,
) : FonteJogos {

    override val nome = "API-Football"
    override val intervaloAoVivoMs = 180_000L

    private val api: ApiFootballApi = Retrofit.Builder()
        .baseUrl("https://v3.football.api-sports.io/")
        .client(cliente)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ApiFootballApi::class.java)

    override suspend fun buscarJogos(agoraMs: Long): List<Jogo> {
        val hoje = dataLocal(agoraMs)
        val resposta = try {
            api.partidas(chave, idTime, hoje.year, hoje.minusDays(1).toString(), hoje.plusDays(DIAS_A_FRENTE).toString())
        } catch (e: HttpException) {
            throw FonteJogosException("API-Football respondeu HTTP ${e.code()}")
        } catch (e: IOException) {
            throw FonteJogosException("sem conexão com a API-Football")
        }
        // A API-Football responde 200 mesmo com erro; o motivo vem em "errors".
        resposta.primeiroErro()?.let { throw FonteJogosException("API-Football: $it") }
        return resposta.response.map { it.paraJogo() }
    }

    companion object {
        const val ID_SAO_PAULO = 126L
        const val DIAS_A_FRENTE = 45L
    }
}

internal interface ApiFootballApi {
    @GET("fixtures")
    suspend fun partidas(
        @Header("x-apisports-key") chave: String,
        @Query("team") idTime: Long,
        @Query("season") temporada: Int,
        @Query("from") de: String,
        @Query("to") ate: String,
        @Query("timezone") fuso: String = "America/Sao_Paulo",
    ): AfResposta
}

@Serializable
internal data class AfResposta(
    /** Lista vazia quando está tudo certo; objeto {campo: mensagem} quando há erro. */
    val errors: JsonElement? = null,
    val response: List<AfPartida> = emptyList(),
) {
    fun primeiroErro(): String? = when (val e = errors) {
        is JsonObject -> e.values.firstOrNull()?.let { (it as? JsonPrimitive)?.content ?: it.toString() }
        is JsonArray -> e.firstOrNull()?.toString()
        else -> null
    }?.take(120)
}

@Serializable
internal data class AfPartida(val fixture: AfFixture, val league: AfLiga? = null, val teams: AfTimes, val goals: AfGols? = null)

@Serializable
internal data class AfFixture(val id: Long, val date: String, val status: AfStatus? = null)

@Serializable
internal data class AfStatus(val short: String? = null)

@Serializable
internal data class AfLiga(val name: String? = null)

@Serializable
internal data class AfTimes(val home: AfTime, val away: AfTime)

@Serializable
internal data class AfTime(val id: Long? = null, val name: String? = null, val logo: String? = null)

@Serializable
internal data class AfGols(val home: Int? = null, val away: Int? = null)

internal fun AfPartida.paraJogo() = Jogo(
    id = fixture.id,
    inicioEpochMs = OffsetDateTime.parse(fixture.date).toInstant().toEpochMilli(),
    mandante = teams.home.paraTime(),
    visitante = teams.away.paraTime(),
    competicao = nomeCompeticao(null, league?.name),
    status = when (fixture.status?.short) {
        "1H", "2H", "ET", "P", "LIVE", "INT" -> StatusJogo.AO_VIVO
        "HT", "BT" -> StatusJogo.INTERVALO
        "FT", "AET", "PEN", "AWD", "WO" -> StatusJogo.ENCERRADO
        "PST", "SUSP" -> StatusJogo.ADIADO
        "CANC", "ABD" -> StatusJogo.CANCELADO
        else -> StatusJogo.AGENDADO // TBD, NS
    },
    golsMandante = goals?.home,
    golsVisitante = goals?.away,
)

private fun AfTime.paraTime(): Time {
    val nomeBonito = nomeTime(ACENTOS[name] ?: name ?: "A definir")
    return Time(id = id ?: 0, nome = nomeBonito, escudoUrl = logo, sigla = siglaDe(nomeBonito))
}

/** A API-Football escreve os nomes sem acento. */
private val ACENTOS = mapOf(
    "Sao Paulo" to "São Paulo", "Gremio" to "Grêmio", "Atletico-MG" to "Atlético-MG",
    "Atletico Paranaense" to "Athletico-PR", "Vasco DA Gama" to "Vasco", "Vitoria" to "Vitória",
    "Ceara" to "Ceará", "Cuiaba" to "Cuiabá", "Goias" to "Goiás", "America Mineiro" to "América-MG",
    "Criciuma" to "Criciúma", "RB Bragantino" to "Bragantino", "Sport Recife" to "Sport",
)

internal fun siglaDe(nome: String): String =
    Normalizer.normalize(nome, Normalizer.Form.NFD).replace(Regex("[^A-Za-z]"), "").take(3).uppercase()
