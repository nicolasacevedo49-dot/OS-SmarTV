package br.com.paravoce.launcher.data.jogos

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Todas as datas e horas do app são mostradas no horário de Brasília. */
val FUSO_SP: ZoneId = ZoneId.of("America/Sao_Paulo")

fun dataLocal(epochMs: Long): LocalDate = Instant.ofEpochMilli(epochMs).atZone(FUSO_SP).toLocalDate()

@Serializable
data class Time(
    val id: Long,
    val nome: String,
    val escudoUrl: String? = null,
    /** Sigla de 3 letras usada quando o escudo não carrega (ex.: "SAO"). */
    val sigla: String = "",
)

@Serializable
enum class StatusJogo { AGENDADO, AO_VIVO, INTERVALO, ENCERRADO, ADIADO, CANCELADO }

@Serializable
data class Jogo(
    val id: Long,
    /** Início em epoch millis (UTC). A conversão para o fuso de São Paulo é feita na UI. */
    val inicioEpochMs: Long,
    val mandante: Time,
    val visitante: Time,
    val competicao: String,
    val status: StatusJogo,
    val golsMandante: Int? = null,
    val golsVisitante: Int? = null,
) {
    val aoVivo: Boolean get() = status == StatusJogo.AO_VIVO || status == StatusJogo.INTERVALO
}

enum class OrigemJogos { REDE, CACHE, EXEMPLO }

data class ResultadoJogos(
    val jogos: List<Jogo>,
    val origem: OrigemJogos,
    /** Quando os dados foram obtidos da API (null para exemplo). */
    val atualizadoEmMs: Long?,
    /** Motivo curto quando a API falhou (para mostrar ao usuário). */
    val aviso: String? = null,
)

/** Uma fonte remota de jogos (football-data.org, API-Football...). */
interface FonteJogos {
    /** Nome curto da fonte, para logs e avisos. */
    val nome: String

    /** Intervalo de atualização enquanto há jogo ao vivo (respeita o limite de cada API). */
    val intervaloAoVivoMs: Long

    /** Jogos do São Paulo de ontem até as próximas semanas (todos os status). */
    suspend fun buscarJogos(agoraMs: Long): List<Jogo>
}

/** Erro de API com mensagem já pronta para a tela (nunca contém a chave). */
class FonteJogosException(mensagem: String) : Exception(mensagem)
