package br.com.paravoce.launcher.ui.titulos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.titulos.TipoTitulo
import br.com.paravoce.launcher.data.titulos.Titulo
import br.com.paravoce.launcher.ui.comum.SuperficieFocavel
import br.com.paravoce.launcher.ui.inicio.EstadoTitulos
import br.com.paravoce.launcher.ui.inicio.EstadoVazio
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Textos
import coil3.compose.AsyncImage

/** Filmes ou séries em alta no Brasil (TMDB). OK abre o app de streaming onde o título está. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AbaTitulos(
    tipo: TipoTitulo,
    estado: EstadoTitulos,
    onTitulo: (Titulo) -> Unit,
    focoAbas: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val oQue = if (tipo == TipoTitulo.FILME) "filmes" else "séries"
    when (estado) {
        EstadoTitulos.Carregando -> EstadoVazio("Carregando $oQue em alta…", "", modifier)
        EstadoTitulos.SemChave -> EstadoVazio(
            "Configure a TMDB para ver $oQue em alta no Brasil",
            "1. Crie uma conta gratuita em themoviedb.org e peça uma chave de API (Configurações → API).\n" +
                "2. No computador, adicione ao local.properties do projeto a linha  TMDB_API_KEY=sua_chave\n" +
                "3. Gere e instale o app de novo (passo a passo no README).",
            modifier,
        )
        is EstadoTitulos.Erro -> EstadoVazio("Não foi possível carregar os $oQue", estado.mensagem, modifier)
        is EstadoTitulos.Pronto -> Column(modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUNAS),
                modifier = Modifier.fillMaxWidth().weight(1f).focusRestorer(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(estado.titulos, key = { _, t -> t.id }) { i, titulo ->
                    CartaoTitulo(
                        titulo,
                        onClick = { onTitulo(titulo) },
                        modifier = if (i < COLUNAS) Modifier.focusProperties { up = focoAbas } else Modifier,
                    )
                }
            }
            // A TMDB exige atribuição em apps que usam a API.
            Text(
                (estado.aviso?.let { "Offline · $it · " } ?: "") +
                    "Dados: TMDB. Este produto usa a API do TMDB, mas não é endossado nem certificado pelo TMDB.",
                style = Textos.Pequeno,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.End).padding(top = 4.dp, end = 8.dp),
            )
        }
    }
}

@Composable
private fun CartaoTitulo(titulo: Titulo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SuperficieFocavel(onClick = onClick, shape = Formas.Tile) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(2f / 3f).background(Cores.CardBase),
                contentAlignment = Alignment.Center,
            ) {
                // Nome por baixo: aparece enquanto o pôster carrega ou se ele não existir.
                Text(
                    titulo.nome,
                    style = Textos.LegendaSub.copy(textAlign = TextAlign.Center),
                    maxLines = 4,
                    modifier = Modifier.padding(8.dp),
                )
                if (titulo.posterUrl != null) {
                    AsyncImage(model = titulo.posterUrl, contentDescription = titulo.nome, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(titulo.nome, style = Textos.LegendaSub.copy(color = Cores.Texto), maxLines = 1, overflow = TextOverflow.Ellipsis)
        titulo.ano?.let { Text(it, style = Textos.Pequeno) }
    }
}

private const val COLUNAS = 6
