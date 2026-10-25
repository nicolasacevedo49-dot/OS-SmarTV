package br.com.paravoce.launcher

import br.com.paravoce.launcher.data.jogos.CacheJogosRepository
import br.com.paravoce.launcher.data.jogos.FonteJogos
import br.com.paravoce.launcher.data.jogos.FonteJogosException
import br.com.paravoce.launcher.data.jogos.Jogo
import br.com.paravoce.launcher.data.jogos.OrigemJogos
import br.com.paravoce.launcher.data.jogos.StatusJogo
import br.com.paravoce.launcher.data.jogos.Time
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.time.Instant

class CacheJogosTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val agora = Instant.parse("2026-10-24T20:00:00Z").toEpochMilli()
    private val jogo = Jogo(7, Instant.parse("2026-10-29T00:30:00Z").toEpochMilli(), Time(1, "Bahia"), Time(1776, "São Paulo"), "Brasileirão", StatusJogo.AGENDADO)

    private class FonteFalsa(var falhar: Boolean, val jogos: List<Jogo>) : FonteJogos {
        var chamadas = 0
        override val nome = "falsa"
        override val intervaloAoVivoMs = 60_000L
        override suspend fun buscarJogos(agoraMs: Long): List<Jogo> {
            chamadas++
            if (falhar) throw FonteJogosException("sem conexão")
            return jogos
        }
    }

    private fun arquivoTemp() = File.createTempFile("jogos", ".json").apply { delete(); deleteOnExit() }

    @Test
    fun `usa a rede, depois o cache valido sem ir a rede, e o cache vencido quando offline`() = runTest {
        val arquivo = arquivoTemp()
        val fonte = FonteFalsa(falhar = false, jogos = listOf(jogo))
        val repo = CacheJogosRepository(fonte, arquivo, json)

        val r1 = repo.proximosJogos(agora)
        assertEquals(OrigemJogos.REDE, r1.origem)
        assertEquals(1, fonte.chamadas)

        // 1 hora depois: cache ainda válido (6 h), não vai à rede.
        val r2 = repo.proximosJogos(agora + 3_600_000)
        assertEquals(OrigemJogos.CACHE, r2.origem)
        assertNull(r2.aviso)
        assertEquals(1, fonte.chamadas)

        // 7 horas depois e sem internet: mostra o último cache com aviso (um repositório novo
        // simula o app reaberto, lendo o cache do disco).
        fonte.falhar = true
        val r3 = CacheJogosRepository(fonte, arquivo, json).proximosJogos(agora + 7 * 3_600_000)
        assertEquals(OrigemJogos.CACHE, r3.origem)
        assertNotNull(r3.aviso)
        assertEquals(listOf(7L), r3.jogos.map { it.id })
    }

    @Test
    fun `sem cache e sem internet mostra exemplos com aviso`() = runTest {
        val repo = CacheJogosRepository(FonteFalsa(falhar = true, jogos = emptyList()), arquivoTemp(), json)
        val r = repo.proximosJogos(agora)
        assertEquals(OrigemJogos.EXEMPLO, r.origem)
        assertNotNull(r.aviso)
        assertEquals(3, r.jogos.size)
    }

    @Test
    fun `sem chave configurada usa exemplos`() = runTest {
        val r = CacheJogosRepository(null, arquivoTemp(), json).proximosJogos(agora)
        assertEquals(OrigemJogos.EXEMPLO, r.origem)
    }
}
