package br.com.paravoce.launcher.ui.spfc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.jogos.StatusJogo
import br.com.paravoce.launcher.ui.comum.Escudo
import br.com.paravoce.launcher.ui.comum.Icones
import br.com.paravoce.launcher.ui.comum.SuperficieFocavel
import br.com.paravoce.launcher.ui.inicio.EstadoJogos
import br.com.paravoce.launcher.ui.inicio.JogoNaTela
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Gradientes
import br.com.paravoce.launcher.ui.tema.Textos

private val LARGURA_COMPACTO = 157.dp
private val ALTURA_LEGENDA = 35.dp
private val ESPACO = 18.dp

/**
 * Aba SPFC: card grande com o próximo jogo (ou o jogo ao vivo) e dois cards menores.
 * O card de destaque existe mesmo carregando, para o foco inicial ter onde ficar.
 */
@Composable
fun AbaSpfc(
    estado: EstadoJogos,
    focoDestaque: FocusRequester,
    onJogo: (JogoNaTela) -> Unit,
    focoAbas: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val jogos = (estado as? EstadoJogos.Pronto)?.jogos.orEmpty()
    val carregando = estado is EstadoJogos.Carregando
    // Cima, a partir de qualquer card, vai para as abas (e não para os botões do topo).
    Row(modifier.fillMaxSize().focusProperties { up = focoAbas }, horizontalArrangement = Arrangement.spacedBy(ESPACO)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            val destaque = jogos.getOrNull(0)
            SuperficieFocavel(
                onClick = { destaque?.let(onJogo) },
                modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focoDestaque),
            ) {
                Box(Modifier.fillMaxSize().background(Gradientes.Card)) {
                    when {
                        destaque != null -> ConteudoDestaque(destaque)
                        !carregando -> Text(
                            "Nenhum jogo do São Paulo agendado",
                            style = Textos.LegendaTitulo.copy(color = Cores.TextoSecundario),
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }
            Legenda(destaque, carregando)
        }
        for (i in 1..2) {
            val jogo = jogos.getOrNull(i)
            if (jogo == null && !carregando) {
                Spacer(Modifier.width(LARGURA_COMPACTO))
                continue
            }
            Column(Modifier.width(LARGURA_COMPACTO).fillMaxHeight()) {
                SuperficieFocavel(
                    onClick = { jogo?.let(onJogo) },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    Box(Modifier.fillMaxSize().background(Gradientes.Card)) {
                        if (jogo != null) ConteudoCompacto(jogo)
                    }
                }
                Legenda(jogo, carregando)
            }
        }
    }
}

@Composable
private fun ConteudoDestaque(item: JogoNaTela) {
    val jogo = item.jogo
    Row(
        Modifier.fillMaxSize().padding(horizontal = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Escudo(jogo.mandante.escudoUrl, jogo.mandante.sigla, 112.dp)
        Column(
            Modifier.weight(1f).padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (jogo.aoVivo) {
                SeloAoVivo(if (jogo.status == StatusJogo.INTERVALO) "INTERVALO" else "AO VIVO")
                Text("${jogo.golsMandante ?: 0} × ${jogo.golsVisitante ?: 0}", style = HORA_GRANDE)
            } else {
                Text(Formatacao.data(jogo.inicioEpochMs), style = DATA_GRANDE)
                Text(Formatacao.hora(jogo.inicioEpochMs), style = HORA_GRANDE)
                if (jogo.status == StatusJogo.ADIADO) Text("adiado", style = Textos.LegendaSub)
            }
            Spacer(Modifier.height(4.dp))
            Canais(item.canais, tamanhoTexto = 13, linhas = 2)
        }
        Escudo(jogo.visitante.escudoUrl, jogo.visitante.sigla, 112.dp)
    }
}

@Composable
private fun ConteudoCompacto(item: JogoNaTela) {
    val jogo = item.jogo
    Column(
        Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Escudo(jogo.mandante.escudoUrl, jogo.mandante.sigla, 46.dp)
            Escudo(jogo.visitante.escudoUrl, jogo.visitante.sigla, 46.dp)
        }
        Spacer(Modifier.weight(1f))
        if (jogo.aoVivo) {
            SeloAoVivo("AO VIVO", pequeno = true)
            Text("${jogo.golsMandante ?: 0} × ${jogo.golsVisitante ?: 0}", style = HORA_MEDIA)
        } else {
            Text(Formatacao.data(jogo.inicioEpochMs), style = DATA_PEQUENA)
            Text(Formatacao.hora(jogo.inicioEpochMs), style = HORA_MEDIA)
        }
        Canais(item.canais, tamanhoTexto = 10, linhas = 3)
    }
}

/** "📺 Premiere, Globo, Globoplay" — o ícone vai junto do texto e quebra linha com ele, como na referência. */
@Composable
private fun Canais(canais: List<String>, tamanhoTexto: Int, linhas: Int) {
    val cor = Color(0xFFD5D9E2)
    val texto = buildAnnotatedString {
        appendInlineContent(ICONE_TV, "[tv]")
        append(" ")
        append(Formatacao.canais(canais))
    }
    val icone = mapOf(
        ICONE_TV to InlineTextContent(
            Placeholder((tamanhoTexto + 2).sp, (tamanhoTexto + 1).sp, PlaceholderVerticalAlign.TextCenter),
        ) { Icon(Icones.Tv, contentDescription = null, tint = cor, modifier = Modifier.fillMaxSize()) },
    )
    Text(
        texto,
        style = TextStyle(fontSize = tamanhoTexto.sp, color = cor, textAlign = TextAlign.Center, lineHeight = (tamanhoTexto + 4).sp),
        maxLines = linhas,
        overflow = TextOverflow.Ellipsis,
        inlineContent = icone,
        modifier = if (linhas > 1) Modifier.fillMaxWidth() else Modifier,
    )
}

private const val ICONE_TV = "tv"

@Composable
private fun SeloAoVivo(texto: String, pequeno: Boolean = false) {
    Box(
        Modifier
            .background(Cores.AoVivo, Formas.Pilula)
            .padding(horizontal = if (pequeno) 8.dp else 10.dp, vertical = 2.dp),
    ) {
        Text(texto, style = TextStyle(fontSize = if (pequeno) 10.sp else 13.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 0.5.sp))
    }
}

/** Altura fixa: o card fica do mesmo tamanho carregando ou pronto (e igual ao esqueleto do tema). */
@Composable
private fun ColumnScope.Legenda(jogo: JogoNaTela?, carregando: Boolean) {
    Spacer(Modifier.height(10.dp))
    Column(Modifier.height(ALTURA_LEGENDA)) { ConteudoLegenda(jogo, carregando) }
}

@Composable
private fun ConteudoLegenda(jogo: JogoNaTela?, carregando: Boolean) {
    if (jogo != null) {
        Text(
            "${jogo.jogo.mandante.nome} × ${jogo.jogo.visitante.nome}",
            style = Textos.LegendaTitulo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(jogo.jogo.competicao, style = Textos.LegendaSub, maxLines = 1)
    } else if (carregando) {
        Box(Modifier.width(140.dp).height(14.dp).background(Cores.CardBase, Formas.Pilula))
        Spacer(Modifier.height(6.dp))
        Box(Modifier.width(80.dp).height(10.dp).background(Cores.CardBase, Formas.Pilula))
    }
}

private val DATA_GRANDE = TextStyle(fontSize = 17.sp, color = Color(0xFFE3E6EC), fontWeight = FontWeight.Medium)
private val HORA_GRANDE = TextStyle(fontSize = 54.sp, color = Cores.Texto, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
private val DATA_PEQUENA = TextStyle(fontSize = 12.sp, color = Color(0xFFE3E6EC), fontWeight = FontWeight.Medium)
private val HORA_MEDIA = TextStyle(fontSize = 30.sp, color = Cores.Texto, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
