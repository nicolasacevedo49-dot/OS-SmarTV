package br.com.paravoce.launcher.data.jogos

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

interface JogosRepository {
    /**
     * Próximos jogos do São Paulo (o jogo ao vivo, se houver, vem primeiro).
     * Só vai à rede se o cache tiver vencido: 6 h normalmente, ~1 min com jogo ao vivo.
     */
    suspend fun proximosJogos(agoraMs: Long = System.currentTimeMillis()): ResultadoJogos

    /** Em quanto tempo vale a pena perguntar de novo (a tela agenda a próxima checagem). */
    fun proximaChecagemMs(resultado: ResultadoJogos, agoraMs: Long = System.currentTimeMillis()): Long
}

class CacheJogosRepository(
    /** null quando não há chave configurada: usa os jogos de exemplo. */
    private val fonte: FonteJogos?,
    private val arquivoCache: File,
    private val json: Json,
) : JogosRepository {

    private val mutex = Mutex()
    private var emMemoria: CacheJogos? = null

    override suspend fun proximosJogos(agoraMs: Long): ResultadoJogos = mutex.withLock {
        val cache = emMemoria ?: lerCache()?.also { emMemoria = it }

        if (fonte == null) {
            return@withLock ResultadoJogos(selecionar(FonteExemplo.jogos(agoraMs), agoraMs), OrigemJogos.EXEMPLO, null,
                aviso = "jogos de exemplo — configure FOOTBALL_API_KEY")
        }

        if (cache != null && !venceu(cache, agoraMs)) {
            return@withLock ResultadoJogos(selecionar(cache.jogos, agoraMs), OrigemJogos.CACHE, cache.salvoEmMs)
        }

        try {
            val jogos = fonte.buscarJogos(agoraMs)
            val novo = CacheJogos(agoraMs, jogos)
            emMemoria = novo
            salvarCache(novo)
            ResultadoJogos(selecionar(jogos, agoraMs), OrigemJogos.REDE, agoraMs)
        } catch (e: FonteJogosException) {
            Log.w(TAG, "Falha em ${fonte.nome}: ${e.message}")
            if (cache != null) {
                // Offline (ou API fora): mostra o último cache, mesmo vencido.
                ResultadoJogos(selecionar(cache.jogos, agoraMs), OrigemJogos.CACHE, cache.salvoEmMs, aviso = e.message)
            } else {
                ResultadoJogos(selecionar(FonteExemplo.jogos(agoraMs), agoraMs), OrigemJogos.EXEMPLO, null,
                    aviso = "jogos de exemplo — ${e.message}")
            }
        }
    }

    override fun proximaChecagemMs(resultado: ResultadoJogos, agoraMs: Long): Long {
        if (fonte == null) return 30 * MINUTO
        val aoVivo = resultado.jogos.any { deveEstarAoVivo(it, agoraMs) }
        if (aoVivo) return fonte.intervaloAoVivoMs
        // API falhou (offline, chave recusada...): tenta de novo sem martelar o servidor.
        if (resultado.aviso != null) return 5 * MINUTO
        val validade = resultado.atualizadoEmMs?.let { it + VALIDADE_MS - agoraMs } ?: 0L
        // Acorda no início do próximo jogo para pegar o "AO VIVO" na hora.
        val ateProximoJogo = resultado.jogos.firstOrNull { it.inicioEpochMs > agoraMs }?.let { it.inicioEpochMs - agoraMs }
        return listOfNotNull(validade, ateProximoJogo, 30 * MINUTO).min().coerceAtLeast(fonte.intervaloAoVivoMs)
    }

    private fun venceu(cache: CacheJogos, agoraMs: Long): Boolean {
        val idade = agoraMs - cache.salvoEmMs
        if (idade < 0) return true // relógio mudou
        val validade = if (cache.jogos.any { deveEstarAoVivo(it, agoraMs) }) fonte!!.intervaloAoVivoMs else VALIDADE_MS
        return idade >= validade
    }

    private fun lerCache(): CacheJogos? = try {
        if (arquivoCache.exists()) json.decodeFromString<CacheJogos>(arquivoCache.readText()) else null
    } catch (e: Exception) {
        Log.w(TAG, "Cache de jogos ilegível, ignorando: ${e.javaClass.simpleName}")
        null
    }

    private suspend fun salvarCache(cache: CacheJogos) = withContext(Dispatchers.IO) {
        try {
            val tmp = File(arquivoCache.parentFile, arquivoCache.name + ".tmp")
            tmp.writeText(json.encodeToString(CacheJogos.serializer(), cache))
            tmp.renameTo(arquivoCache)
        } catch (e: Exception) {
            Log.w(TAG, "Não salvou cache de jogos: ${e.javaClass.simpleName}")
        }
    }

    companion object {
        private const val TAG = "ParaVoce/Jogos"
        private const val MINUTO = 60_000L
        const val VALIDADE_MS = 6 * 60 * MINUTO
        /** Um jogo dura ~2 h com intervalo e acréscimos; margem para prorrogação/pênaltis. */
        private const val DURACAO_MAX_MS = 150 * MINUTO

        /** Jogo marcado como ao vivo, ou que pelo horário deveria estar acontecendo. */
        fun deveEstarAoVivo(jogo: Jogo, agoraMs: Long): Boolean = jogo.aoVivo ||
            (jogo.status == StatusJogo.AGENDADO && agoraMs in jogo.inicioEpochMs..(jogo.inicioEpochMs + DURACAO_MAX_MS))

        /** Ao vivo primeiro, depois os próximos por data; no máximo 3 (destaque + 2). */
        fun selecionar(jogos: List<Jogo>, agoraMs: Long): List<Jogo> {
            val aoVivo = jogos.filter { it.aoVivo }
            val proximos = jogos
                .filter { it.status == StatusJogo.AGENDADO || it.status == StatusJogo.ADIADO }
                .filter { it.inicioEpochMs + DURACAO_MAX_MS > agoraMs }
                .sortedBy { it.inicioEpochMs }
            return (aoVivo + proximos).distinctBy { it.id }.take(3)
        }
    }
}

@Serializable
internal data class CacheJogos(val salvoEmMs: Long, val jogos: List<Jogo>)
