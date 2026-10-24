package br.com.paravoce.launcher.ui.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.apps.AppInfo
import br.com.paravoce.launcher.ui.comum.BotaoRedondo
import br.com.paravoce.launcher.ui.comum.Icones
import br.com.paravoce.launcher.ui.comum.ImagemDoApp
import br.com.paravoce.launcher.ui.comum.SuperficieFocavel
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Textos

val LARGURA_TILE = 96.dp
val ALTURA_TILE = 54.dp

/** Barra inferior translúcida com os apps favoritos e o lápis de edição no fim. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Dock(
    favoritos: List<AppInfo>?,
    onAbrir: (AppInfo) -> Unit,
    onEditar: () -> Unit,
    modifier: Modifier = Modifier,
    focoLapis: FocusRequester = remember { FocusRequester() },
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(Cores.Dock, Formas.Dock),
    ) {
        Row(Modifier.fillMaxWidth().align(Alignment.CenterStart).padding(end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (favoritos == null) {
                Spacer(Modifier.weight(1f))
            } else if (favoritos.isEmpty()) {
                Text(
                    "Nenhum favorito instalado — use o lápis para escolher apps",
                    style = Textos.LegendaSub,
                    modifier = Modifier.weight(1f).padding(start = 24.dp),
                )
            } else {
                LazyRow(
                    modifier = Modifier.weight(1f).clip(Formas.Dock).focusRestorer(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(favoritos, key = { it.pacote }) { app ->
                        SuperficieFocavel(onClick = { onAbrir(app) }, shape = Formas.Tile) {
                            ImagemDoApp(app, LARGURA_TILE, ALTURA_TILE, Modifier.clip(Formas.Tile))
                        }
                    }
                }
            }
            BotaoRedondo(Icones.Lapis, "Editar favoritos", onEditar, Modifier.focusRequester(focoLapis), tamanho = 44.dp, tamanhoIcone = 20.dp)
        }
    }
}
