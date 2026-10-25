package br.com.paravoce.launcher

import br.com.paravoce.launcher.data.sistema.AppsDeTransmissao
import br.com.paravoce.launcher.data.titulos.TipoTitulo
import br.com.paravoce.launcher.data.titulos.TmdbPagina
import br.com.paravoce.launcher.data.titulos.TmdbProvedores
import br.com.paravoce.launcher.data.titulos.paraTitulo
import br.com.paravoce.launcher.data.titulos.provedoresOrdenados
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TitulosTest {

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

    @Test
    fun `tmdb - converte filmes e series`() {
        val filmes = json.decodeFromString<TmdbPagina>(
            """{"page":1,"results":[
               {"id":1,"title":"Filme A","poster_path":"/a.jpg","release_date":"2026-09-30","adult":false},
               {"id":2,"title":"","poster_path":null},
               {"id":3,"title":"Sem data","poster_path":null,"release_date":""}],"total_pages":10}""",
        ).results.mapNotNull { it.paraTitulo(TipoTitulo.FILME) }
        assertEquals(listOf("Filme A", "Sem data"), filmes.map { it.nome })
        assertEquals("2026", filmes[0].ano)
        assertEquals("https://image.tmdb.org/t/p/w185/a.jpg", filmes[0].posterUrl)
        assertNull(filmes[1].ano)
        assertNull(filmes[1].posterUrl)

        val serie = json.decodeFromString<TmdbPagina>("""{"results":[{"id":9,"name":"Série B","first_air_date":"2025-01-02"}]}""")
            .results.single().paraTitulo(TipoTitulo.SERIE)!!
        assertEquals("Série B", serie.nome)
        assertEquals("2025", serie.ano)
    }

    @Test
    fun `tmdb - provedores do Brasil, assinatura primeiro, sem repetir`() {
        val r = json.decodeFromString<TmdbProvedores>(
            """{"id":1,"results":{
               "US":{"flatrate":[{"provider_id":15,"provider_name":"Hulu","display_priority":1}]},
               "BR":{"link":"x",
                 "flatrate":[{"provider_id":337,"provider_name":"Disney Plus","display_priority":5},
                             {"provider_id":8,"provider_name":"Netflix","display_priority":1}],
                 "ads":[{"provider_id":8,"provider_name":"Netflix","display_priority":3},
                        {"provider_id":999,"provider_name":"Pluto TV","display_priority":2}],
                 "rent":[{"provider_id":2,"provider_name":"Apple TV","display_priority":1}]}}}""",
        )
        val br = provedoresOrdenados(r.results.getValue("BR"))
        assertEquals(listOf("Netflix", "Disney Plus", "Pluto TV"), br.map { it.nome })
    }

    @Test
    fun `nomes de provedores e canais viram pacotes de apps`() {
        assertEquals(listOf("com.amazon.amazonvideo.livingroom"), AppsDeTransmissao.pacotesPara(listOf("Amazon Prime Video")))
        assertEquals(listOf("com.netflix.ninja"), AppsDeTransmissao.pacotesPara(listOf("Netflix basic with Ads")))
        assertEquals(listOf("com.disney.disneyplus"), AppsDeTransmissao.pacotesPara(listOf("Disney Plus")))
        assertEquals(listOf("com.wbd.stream", "com.hbo.hbonow"), AppsDeTransmissao.pacotesPara(listOf("HBO Max")))
        assertEquals(listOf("com.globo.globotv", "com.google.android.youtube.tv"), AppsDeTransmissao.pacotesPara(listOf("Premiere", "Ge TV")))
        assertEquals(emptyList<String>(), AppsDeTransmissao.pacotesPara(listOf("Claro video")))
    }
}
