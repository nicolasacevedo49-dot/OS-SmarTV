package br.com.paravoce.launcher.data.transmissoes

import android.content.Context
import android.util.Log
import br.com.paravoce.launcher.data.jogos.Jogo
import br.com.paravoce.launcher.data.jogos.dataLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.Normalizer

/** Canais de transmissão de cada jogo, editados à mão em assets/transmissoes.json. */
interface TransmissoesRepository {
    /** Canais do jogo, ou lista vazia se não houver entrada ("Transmissão a confirmar"). */
    suspend fun canais(jogo: Jogo): List<String>
}

@Serializable
data class ArquivoTransmissoes(val jogos: List<EntradaTransmissao> = emptyList())

@Serializable
data class EntradaTransmissao(
    /** AAAA-MM-DD no horário de Brasília. */
    val data: String,
    /** Nome do adversário (com ou sem acento; basta conter o nome). */
    val adversario: String,
    val canais: List<String>,
)

/**
 * Lê o JSON dos assets. Se TRANSMISSOES_URL estiver configurada, tenta antes a versão remota
 * (guardada em cache por 6 h; sem rede, usa o último download ou os assets).
 */
class JsonTransmissoesRepository(
    private val context: Context,
    private val json: Json,
    private val urlRemota: String,
    private val cliente: () -> OkHttpClient,
    /** Nome do nosso time já normalizado (minúsculo, sem acento nem espaço). */
    private val nomeSaoPaulo: String = "saopaulo",
) : TransmissoesRepository {

    private val mutex = Mutex()
    private var carregado: ArquivoTransmissoes? = null
    private var carregadoEmMs = 0L
    private val cacheRemoto = File(context.filesDir, "transmissoes-remoto.json")

    override suspend fun canais(jogo: Jogo): List<String> = encontrarCanais(arquivo(), jogo, nomeSaoPaulo)

    private suspend fun arquivo(): ArquivoTransmissoes = mutex.withLock {
        val agora = System.currentTimeMillis()
        carregado?.takeIf { urlRemota.isBlank() || agora - carregadoEmMs < VALIDADE_MS }?.let { return it }
        withContext(Dispatchers.IO) {
            val texto = (if (urlRemota.isNotBlank()) baixarRemoto() else null)
                ?: cacheRemoto.takeIf { urlRemota.isNotBlank() && it.exists() }?.readText()
                ?: context.assets.open("transmissoes.json").bufferedReader().use { it.readText() }
            (try {
                json.decodeFromString<ArquivoTransmissoes>(texto)
            } catch (e: Exception) {
                Log.w(TAG, "transmissoes.json inválido: ${e.message?.take(120)}")
                ArquivoTransmissoes()
            }).also { carregado = it; carregadoEmMs = agora }
        }
    }

    private fun baixarRemoto(): String? = try {
        cliente().newCall(Request.Builder().url(urlRemota).build()).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()?.also { cacheRemoto.writeText(it) }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Sem transmissões remotas: ${e.javaClass.simpleName}")
        null
    }

    private companion object {
        const val TAG = "ParaVoce/Transmissoes"
        const val VALIDADE_MS = 6 * 60 * 60_000L
    }
}

/** Mesma data (horário de Brasília) e adversário contido no nome (ou vice-versa), sem acentos. */
internal fun encontrarCanais(arquivo: ArquivoTransmissoes, jogo: Jogo, nomeSaoPaulo: String = "saopaulo"): List<String> {
    val data = dataLocal(jogo.inicioEpochMs).toString()
    val adversario = listOf(jogo.mandante.nome, jogo.visitante.nome)
        .firstOrNull { !normalizar(it).contains(nomeSaoPaulo) }
        ?.let(::normalizar) ?: return emptyList()
    return arquivo.jogos.firstOrNull { entrada ->
        val alvo = normalizar(entrada.adversario)
        entrada.data == data && alvo.isNotEmpty() && (adversario.contains(alvo) || alvo.contains(adversario))
    }?.canais.orEmpty()
}

private fun normalizar(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("[^a-z0-9]"), "")
