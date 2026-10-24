package br.com.paravoce.launcher.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import br.com.paravoce.launcher.ui.tema.Textos

/** Estado vazio elegante (usado nas abas que ainda não têm conteúdo). */
@Composable
fun EstadoVazio(titulo: String, texto: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(titulo, style = Textos.LegendaTitulo.copy(textAlign = TextAlign.Center))
            Text(texto, style = Textos.LegendaSub.copy(textAlign = TextAlign.Center))
        }
    }
}
