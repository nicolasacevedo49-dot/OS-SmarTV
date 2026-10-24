package br.com.paravoce.launcher.data.sistema

import java.text.Normalizer

/**
 * Qual app abre cada canal de transmissão (para o clique no card do jogo).
 * Chave = nome do canal normalizado (minúsculo, sem acento nem espaço).
 */
object AppsDeTransmissao {
    private val PACOTES = mapOf(
        "premiere" to listOf("com.globo.globotv"),
        "globo" to listOf("com.globo.globotv"),
        "globoplay" to listOf("com.globo.globotv"),
        "sportv" to listOf("com.globo.globotv"),
        "getv" to listOf("com.google.android.youtube.tv"),
        "cazetv" to listOf("com.google.android.youtube.tv"),
        "youtube" to listOf("com.google.android.youtube.tv"),
        "primevideo" to listOf("com.amazon.amazonvideo.livingroom"),
        "amazon" to listOf("com.amazon.amazonvideo.livingroom"),
        "disney" to listOf("com.disney.disneyplus"),
        "espn" to listOf("com.disney.disneyplus"),
        "max" to listOf("com.wbd.stream", "com.hbo.hbonow"),
        "tnt" to listOf("com.wbd.stream", "com.hbo.hbonow"),
        "paramount" to listOf("com.cbs.ca", "com.cbs.ott"),
    )

    /** Pacotes candidatos, na ordem dos canais. */
    fun pacotesPara(canais: List<String>): List<String> = canais.flatMap { canal ->
        val chave = Normalizer.normalize(canal.lowercase(), Normalizer.Form.NFD).replace(Regex("[^a-z0-9]"), "")
        PACOTES.entries.filter { chave.startsWith(it.key) }.flatMap { it.value }
    }.distinct()
}
