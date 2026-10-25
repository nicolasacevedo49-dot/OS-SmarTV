package br.com.paravoce.launcher.ui.inicio

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import br.com.paravoce.launcher.R
import br.com.paravoce.launcher.ui.comum.BotaoRedondo
import br.com.paravoce.launcher.ui.comum.Icones
import br.com.paravoce.launcher.ui.comum.Relogio
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import br.com.paravoce.launcher.ui.tema.Textos

@Composable
fun Cabecalho(
    aba: Aba,
    onAba: (Aba) -> Unit,
    onEntradas: () -> Unit,
    onRede: () -> Unit,
    onConfiguracoes: () -> Unit,
    onProgramar: () -> Unit,
    status: String?,
    focoAbas: Map<Aba, FocusRequester>,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Para você", style = Textos.Titulo)
            Spacer(Modifier.weight(1f))
            BotaoRedondo(Icones.Entradas, "Entradas (HDMI)", onEntradas)
            Spacer(Modifier.width(10.dp))
            BotaoRedondo(Icones.Wifi, "Rede e Wi-Fi", onRede)
            Spacer(Modifier.width(10.dp))
            BotaoRedondo(Icones.Configuracoes, "Configurações", onConfiguracoes)
            Spacer(Modifier.width(10.dp))
            BotaoRedondo(Icones.Temporizador, "Programar a TV (temporizador)", onProgramar)
            Spacer(Modifier.width(20.dp))
            Relogio(Textos.Relogio)
            Spacer(Modifier.width(16.dp))
            // Logo: só decoração, não recebe foco.
            Image(painterResource(R.drawable.logo_topo), contentDescription = null, modifier = Modifier.height(28.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Abas(aba, onAba, focoAbas)
            Spacer(Modifier.weight(1f))
            if (status != null) {
                Text(status, style = Textos.Pequeno, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 420.dp))
            }
        }
    }
}

/** Chips das abas. Ao subir para esta linha o foco cai na aba selecionada; focar uma aba já a seleciona. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Abas(aba: Aba, onAba: (Aba) -> Unit, requesters: Map<Aba, FocusRequester>) {
    Row(
        // Entrando nesta linha pela navegação, o foco cai na aba selecionada.
        Modifier.focusRestorer(requesters.getValue(aba)),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Aba.entries.forEach { a ->
            ChipAba(a.titulo, selecionada = a == aba, onSelecionar = { onAba(a) }, modifier = Modifier.focusRequester(requesters.getValue(a)))
        }
    }
}

@Composable
private fun ChipAba(titulo: String, selecionada: Boolean, onSelecionar: () -> Unit, modifier: Modifier = Modifier) {
    var focada by remember { mutableStateOf(false) }
    Box(
        modifier
            .graphicsLayer {
                val e = if (focada) 1.05f else 1f
                scaleX = e; scaleY = e
            }
            // Pílula branca já é a cor de "selecionada"; o foco ganha um anel branco por fora.
            .border(2.dp, if (focada) Cores.Borda else Color.Transparent, Formas.Pilula)
            .padding(3.dp)
            .background(
                when {
                    selecionada -> Cores.ChipSelecionado
                    focada -> Cores.CardFocado
                    else -> Color.Transparent
                },
                Formas.Pilula,
            )
            .onFocusChanged {
                focada = it.isFocused
                if (it.isFocused && !selecionada) onSelecionar()
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSelecionar)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            titulo,
            style = Textos.Aba.copy(
                color = when {
                    selecionada -> Cores.TextoChipSelecionado
                    focada -> Cores.Texto
                    else -> Cores.TextoSecundario
                },
            ),
        )
    }
}
