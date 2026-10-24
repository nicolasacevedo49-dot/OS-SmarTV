package br.com.paravoce.launcher.ui.explorar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.apps.AppInfo
import br.com.paravoce.launcher.ui.comum.ImagemDoApp
import br.com.paravoce.launcher.ui.comum.SuperficieFocavel
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Textos

/** Todos os apps de TV instalados, em ordem alfabética, com os banners oficiais. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AbaExplorar(apps: List<AppInfo>, onAbrir: (AppInfo) -> Unit, focoAbas: FocusRequester, modifier: Modifier = Modifier) {
    if (apps.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carregando apps…", style = Textos.LegendaSub)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUNAS),
        modifier = modifier.fillMaxSize().focusRestorer(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(apps, key = { _, app -> app.pacote }) { i, app ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SuperficieFocavel(
                    onClick = { onAbrir(app) },
                    shape = Formas.Tile,
                    modifier = if (i < COLUNAS) Modifier.focusProperties { up = focoAbas } else Modifier,
                ) {
                    ImagemDoApp(app, 156.dp, 88.dp, Modifier.clip(Formas.Tile))
                }
                Spacer(Modifier.height(6.dp))
                Text(app.nome, style = Textos.LegendaSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private const val COLUNAS = 5
