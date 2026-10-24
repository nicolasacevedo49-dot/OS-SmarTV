package br.com.paravoce.launcher.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/**
 * Cores: meio-termo entre a especificação (#0E131C / #1A2130) e a imagem de referência,
 * que é mais clara. Em painel de TV barato, tons muito escuros viram preto. Ver DECISIONS.md.
 */
object Cores {
    val FundoTopo = Color(0xFF151C2A)
    val FundoBase = Color(0xFF0E131C)
    val CardTopo = Color(0xFF283044)
    val CardBase = Color(0xFF1A2130)
    val CardFocado = Color(0xFF323B52)
    val Dock = Color(0x99232B3B)          // translúcido, sem blur
    val BotaoRedondo = Color(0xFF252D3D)
    val Texto = Color(0xFFFFFFFF)
    val TextoSecundario = Color(0xFF9097A6)
    val TextoApagado = Color(0xFF6B7282)
    val ChipSelecionado = Color(0xFFFFFFFF)
    val TextoChipSelecionado = Color(0xFF111724)
    val AoVivo = Color(0xFFE53935)
    val Borda = Color(0xFFFFFFFF)
}

object Formas {
    val Card = RoundedCornerShape(16.dp)
    val Tile = RoundedCornerShape(10.dp)
    val Dock = RoundedCornerShape(24.dp)
    val Pilula = RoundedCornerShape(50)
}

object Gradientes {
    val Fundo = Brush.verticalGradient(listOf(Cores.FundoTopo, Cores.FundoBase))
    val Card = Brush.verticalGradient(listOf(Cores.CardTopo, Cores.CardBase))
}

object Textos {
    val Titulo = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Cores.Texto, letterSpacing = (-0.5).sp)
    val Aba = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val Relogio = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Cores.Texto)
    val LegendaTitulo = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Cores.Texto)
    val LegendaSub = TextStyle(fontSize = 12.sp, color = Cores.TextoSecundario)
    val Pequeno = TextStyle(fontSize = 11.sp, color = Cores.TextoApagado)
}

@Composable
fun TemaParaVoce(conteudo: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Cores.FundoBase,
            surface = Cores.CardBase,
            onSurface = Cores.Texto,
            border = Cores.Borda,
        ),
        content = conteudo,
    )
}
