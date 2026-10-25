package br.com.paravoce.launcher

import br.com.paravoce.launcher.data.jogos.AfResposta
import br.com.paravoce.launcher.data.jogos.CacheJogosRepository
import br.com.paravoce.launcher.data.jogos.FdRespostaPartidas
import br.com.paravoce.launcher.data.jogos.Jogo
import br.com.paravoce.launcher.data.jogos.StatusJogo
import br.com.paravoce.launcher.data.jogos.Time
import br.com.paravoce.launcher.data.jogos.paraJogo
import br.com.paravoce.launcher.data.transmissoes.ArquivoTransmissoes
import br.com.paravoce.launcher.data.transmissoes.EntradaTransmissao
import br.com.paravoce.launcher.data.transmissoes.encontrarCanais
import br.com.paravoce.launcher.ui.spfc.Formatacao
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class JogosTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

    @Test
    fun `football-data - converte partida no formato da API v4`() {
        val resposta = json.decodeFromString<FdRespostaPartidas>(
            """
            {"filters":{},"resultSet":{"count":1},"matches":[{
              "area":{"name":"Brazil"},"competition":{"id":2013,"name":"Campeonato Brasileiro Série A","code":"BSA"},
              "id":555,"utcDate":"2026-11-05T00:30:00Z","status":"TIMED","matchday":31,
              "homeTeam":{"id":1776,"name":"São Paulo FC","shortName":"São Paulo","tla":"PAU","crest":"https://crests.football-data.org/1776.png"},
              "awayTeam":{"id":1779,"name":"SC Corinthians Paulista","shortName":"Corinthians","tla":"COR","crest":"https://crests.football-data.org/1779.png"},
              "score":{"winner":null,"duration":"REGULAR","fullTime":{"home":null,"away":null}},"odds":{},"referees":[]}]}
            """.trimIndent(),
        )
        val jogo = resposta.matches.single().paraJogo()
        assertEquals("São Paulo", jogo.mandante.nome)
        assertEquals("SAO", jogo.mandante.sigla)
        assertEquals("Corinthians", jogo.visitante.nome)
        assertEquals("Brasileirão", jogo.competicao)
        assertEquals(StatusJogo.AGENDADO, jogo.status)
        // 00:30 UTC do dia 5 = 21:30 do dia 4 em Brasília (sem horário de verão).
        assertEquals("qua., 04/11", Formatacao.data(jogo.inicioEpochMs))
        assertEquals("21:30", Formatacao.hora(jogo.inicioEpochMs))
    }

    @Test
    fun `football-data - status ao vivo e placar`() {
        val resposta = json.decodeFromString<FdRespostaPartidas>(
            """{"matches":[{"id":1,"utcDate":"2026-10-24T19:30:00Z","status":"IN_PLAY",
               "homeTeam":{"id":4364,"shortName":"Mirassol","tla":"MIR"},"awayTeam":{"id":1776,"shortName":"São Paulo","tla":"PAU"},
               "score":{"fullTime":{"home":1,"away":2}}}]}""",
        )
        val jogo = resposta.matches.single().paraJogo()
        assertTrue(jogo.aoVivo)
        assertEquals(1, jogo.golsMandante)
        assertEquals(2, jogo.golsVisitante)
        assertEquals("Futebol", jogo.competicao) // sem competição informada
    }

    @Test
    fun `api-football - converte partida e le erros em objeto ou lista`() {
        val ok = json.decodeFromString<AfResposta>(
            """{"errors":[],"results":1,"response":[{
               "fixture":{"id":9,"date":"2026-10-28T21:30:00-03:00","status":{"short":"HT"}},
               "league":{"name":"Serie A"},"teams":{"home":{"id":118,"name":"Bahia","logo":"x"},"away":{"id":126,"name":"Sao Paulo","logo":"y"}},
               "goals":{"home":0,"away":0}}]}""",
        )
        assertNull(ok.primeiroErro())
        val jogo = ok.response.single().paraJogo()
        assertEquals(StatusJogo.INTERVALO, jogo.status)
        assertEquals("São Paulo", jogo.visitante.nome)
        assertEquals("Brasileirão", jogo.competicao)
        assertEquals("21:30", Formatacao.hora(jogo.inicioEpochMs))

        val erro = json.decodeFromString<AfResposta>("""{"errors":{"token":"Error/Missing application key."},"response":[]}""")
        assertEquals("Error/Missing application key.", erro.primeiroErro())
    }

    @Test
    fun `selecao - ao vivo primeiro, depois os proximos, no maximo 3`() {
        val agora = Instant.parse("2026-10-24T20:00:00Z").toEpochMilli()
        fun jogo(id: Long, inicio: String, status: StatusJogo) =
            Jogo(id, Instant.parse(inicio).toEpochMilli(), Time(1, "A"), Time(2, "B"), "X", status)
        val lista = listOf(
            jogo(1, "2026-10-20T19:00:00Z", StatusJogo.ENCERRADO),
            jogo(2, "2026-11-05T00:30:00Z", StatusJogo.AGENDADO),
            jogo(3, "2026-10-29T00:30:00Z", StatusJogo.AGENDADO),
            jogo(4, "2026-10-24T19:30:00Z", StatusJogo.AO_VIVO),
            jogo(5, "2026-11-18T00:00:00Z", StatusJogo.AGENDADO),
        )
        assertEquals(listOf(4L, 3L, 2L), CacheJogosRepository.selecionar(lista, agora).map { it.id })
    }

    @Test
    fun `transmissoes - casa por data de Brasilia e adversario sem acento`() {
        val arquivo = ArquivoTransmissoes(
            listOf(
                EntradaTransmissao("2026-11-04", "corinthians", listOf("Premiere", "Globo")),
                EntradaTransmissao("2026-10-28", "Grêmio", listOf("Premiere")),
            ),
        )
        val inicio = Instant.parse("2026-11-05T00:30:00Z").toEpochMilli() // 04/11 21:30 em Brasília
        val jogo = Jogo(1, inicio, Time(1776, "São Paulo"), Time(1779, "SC Corinthians Paulista"), "Brasileirão", StatusJogo.AGENDADO)
        assertEquals(listOf("Premiere", "Globo"), encontrarCanais(arquivo, jogo))

        val semEntrada = jogo.copy(visitante = Time(2, "Palmeiras"))
        assertTrue(encontrarCanais(arquivo, semEntrada).isEmpty())
        assertEquals("Transmissão a confirmar", Formatacao.canais(emptyList()))
        assertEquals("Premiere, Ge TV", Formatacao.canais(listOf("Premiere", "Ge TV")))
    }
}
