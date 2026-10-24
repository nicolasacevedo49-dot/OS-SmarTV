package br.com.paravoce.launcher.ui.dock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as itemsIndexedGrade
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.apps.AppInfo
import br.com.paravoce.launcher.ui.comum.Icones
import br.com.paravoce.launcher.ui.comum.ImagemDoApp
import br.com.paravoce.launcher.ui.comum.SuperficieFocavel
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Gradientes
import br.com.paravoce.launcher.ui.tema.Textos
import kotlinx.coroutines.android.awaitFrame

/**
 * Tela de edição do dock. OK num favorito seleciona; aparecem as ações mover/remover.
 * Embaixo ficam todos os apps: OK põe no fim do dock ou tira (o item não some da grade,
 * então o foco nunca se perde). Voltar desmarca ou sai.
 * Cada mudança é salva na hora (DataStore).
 */
@Composable
fun EditorFavoritos(
    favoritos: List<AppInfo>,
    todos: List<AppInfo>,
    onAdicionar: (AppInfo) -> Unit,
    onRemover: (AppInfo) -> Unit,
    onMover: (AppInfo, Int) -> Unit,
    onRestaurarPadrao: () -> Unit,
    onFechar: () -> Unit,
) {
    var selecionado by remember { mutableStateOf<String?>(null) }
    val focoInicial = remember { FocusRequester() }
    val focoAcoes = remember { FocusRequester() }
    val noDock = remember(favoritos) { favoritos.map { it.pacote }.toSet() }
    val appSelecionado = favoritos.firstOrNull { it.pacote == selecionado }

    BackHandler {
        if (selecionado != null) selecionado = null else onFechar()
    }
    LaunchedEffect(Unit) {
        awaitFrame()
        runCatching { focoInicial.requestFocus() }
    }
    // Ao selecionar, o foco vai para as ações; ao desmarcar/remover, as ações somem e o foco volta ao dock.
    var haviaSelecao by remember { mutableStateOf(false) }
    LaunchedEffect(selecionado) {
        awaitFrame()
        if (selecionado != null) runCatching { focoAcoes.requestFocus() }
        else if (haviaSelecao) runCatching { focoInicial.requestFocus() }
        haviaSelecao = selecionado != null
    }

    Box(Modifier.fillMaxSize().background(Gradientes.Fundo)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Editar favoritos", style = Textos.Titulo.copy(fontSize = 28.sp))
                    Text(
                        "OK num favorito para mover ou remover · OK num app abaixo para pôr ou tirar do dock · Voltar para sair",
                        style = Textos.LegendaSub,
                    )
                }
                BotaoTexto(Icones.Restaurar, "Restaurar padrão", onRestaurarPadrao)
                Spacer(Modifier.width(12.dp))
                BotaoTexto(Icones.Concluir, "Concluir", onFechar)
            }

            Spacer(Modifier.height(18.dp))
            Text("No dock (${favoritos.size})", style = Textos.LegendaTitulo)
            Spacer(Modifier.height(4.dp))
            if (favoritos.isEmpty()) {
                Text("Vazio — adicione apps abaixo.", style = Textos.LegendaSub, modifier = Modifier.height(78.dp).padding(top = 20.dp))
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(favoritos, key = { _, app -> app.pacote }) { i, app ->
                        val marcado = app.pacote == selecionado
                        SuperficieFocavel(
                            onClick = { selecionado = if (marcado) null else app.pacote },
                            shape = Formas.Tile,
                            modifier = (if (i == 0) Modifier.focusRequester(focoInicial) else Modifier)
                                .then(if (marcado) Modifier.border(BorderStroke(3.dp, Cores.AoVivo), Formas.Tile) else Modifier),
                        ) {
                            ImagemDoApp(app, LARGURA_TILE, ALTURA_TILE, Modifier.clip(Formas.Tile))
                        }
                    }
                }
            }

            // Ações do favorito selecionado (ocupa sempre a mesma altura para a tela não pular).
            Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                if (appSelecionado != null) {
                    Text(appSelecionado.nome, style = Textos.LegendaTitulo, modifier = Modifier.padding(end = 14.dp))
                    BotaoTexto(Icones.Esquerda, "Mover para a esquerda", { onMover(appSelecionado, -1) }, Modifier.focusRequester(focoAcoes))
                    Spacer(Modifier.width(10.dp))
                    BotaoTexto(Icones.Direita, "Mover para a direita", { onMover(appSelecionado, +1) })
                    Spacer(Modifier.width(10.dp))
                    BotaoTexto(Icones.Remover, "Remover", { onRemover(appSelecionado); selecionado = null })
                }
            }

            Text("Todos os apps (✓ = no dock)", style = Textos.LegendaTitulo)
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexedGrade(todos, key = { _, app -> app.pacote }) { i, app ->
                    val estaNoDock = app.pacote in noDock
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SuperficieFocavel(
                            onClick = { if (estaNoDock) onRemover(app) else onAdicionar(app) },
                            shape = Formas.Tile,
                            modifier = if (favoritos.isEmpty() && i == 0) Modifier.focusRequester(focoInicial) else Modifier,
                        ) {
                            ImagemDoApp(app, LARGURA_TILE, ALTURA_TILE, Modifier.clip(Formas.Tile))
                            if (estaNoDock) SeloNoDock(Modifier.align(Alignment.TopEnd).padding(4.dp))
                        }
                        Text(app.nome, style = Textos.Pequeno, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SeloNoDock(modifier: Modifier = Modifier) {
    Box(modifier.size(20.dp).background(Cores.Texto, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icones.Concluir, contentDescription = "No dock", tint = Cores.TextoChipSelecionado, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun BotaoTexto(icone: ImageVector, texto: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SuperficieFocavel(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = Formas.Pilula,
        cor = Cores.BotaoRedondo,
        corFocada = Cores.CardFocado,
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icone, contentDescription = null, tint = Cores.Texto, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(texto, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Cores.Texto))
        }
    }
}
