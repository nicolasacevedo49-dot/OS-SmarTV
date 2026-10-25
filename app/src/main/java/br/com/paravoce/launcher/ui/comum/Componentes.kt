package br.com.paravoce.launcher.ui.comum

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import br.com.paravoce.launcher.data.apps.AppInfo
import br.com.paravoce.launcher.data.apps.ImagemApp
import br.com.paravoce.launcher.data.jogos.FUSO_SP
import br.com.paravoce.launcher.ui.tema.Cores
import br.com.paravoce.launcher.ui.tema.Formas
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** false dentro de uma aba escondida (mantida montada): nada ali recebe foco. */
val LocalFocavel = compositionLocalOf { true }

/** Carrega banner/ícone dos apps (fornecido pela MainActivity). */
val LocalImagensApps = staticCompositionLocalOf<suspend (AppInfo, Int, Int) -> ImagemApp?> { { _, _, _ -> null } }

/**
 * Superfície focável padrão do app: no foco, escala 1,05 + borda branca.
 * Feita com modificadores do Compose em vez do Surface do tv-material: o Surface cria vários
 * estados animados (cor, escala, borda, brilho) por elemento, o que pesava no primeiro frame
 * desta TV. Aqui só a escala anima, por 120 ms. Ver docs/PERFORMANCE.md.
 */
@Composable
fun SuperficieFocavel(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = Formas.Card,
    cor: Color = Color.Transparent,
    corFocada: Color = cor,
    escalaFoco: Float = 1.05f,
    larguraBorda: Dp = 2.dp,
    onLongClick: (() -> Unit)? = null,
    conteudo: @Composable BoxScope.() -> Unit,
) {
    var focado by remember { mutableStateOf(false) }
    val escala by animateFloatAsState(if (focado) escalaFoco else 1f, tween(120), label = "escala")
    val podeFocar = LocalFocavel.current
    Box(
        modifier
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .onFocusChanged { focado = it.isFocused }
            .then(if (focado) Modifier.border(larguraBorda, Cores.Borda, shape) else Modifier)
            .clip(shape)
            .background(if (focado) corFocada else cor)
            .focusProperties { canFocus = podeFocar }
            .then(
                if (onLongClick == null) Modifier.clickable(interactionSource = null, indication = null, onClick = onClick)
                else Modifier.combinedClickable(interactionSource = null, indication = null, onClick = onClick, onLongClick = onLongClick),
            ),
        content = conteudo,
    )
}

/** Botão circular pequeno do topo e do dock. */
@Composable
fun BotaoRedondo(
    icone: ImageVector,
    descricao: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tamanho: Dp = 36.dp,
    tamanhoIcone: Dp = 18.dp,
    cor: Color = Cores.BotaoRedondo,
) {
    SuperficieFocavel(
        onClick = onClick,
        modifier = modifier.size(tamanho),
        shape = CircleShape,
        cor = cor,
        corFocada = Color(0xFF3A4459),
        escalaFoco = 1.1f,
    ) {
        Icon(icone, contentDescription = descricao, tint = Cores.Texto, modifier = Modifier.align(Alignment.Center).size(tamanhoIcone))
    }
}

/** Relógio HH:mm; só atualiza enquanto a tela está visível. */
@Composable
fun Relogio(estilo: TextStyle, modifier: Modifier = Modifier) {
    val formato = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var hora by remember { mutableStateOf(LocalTime.now(FUSO_SP).format(formato)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val agora = LocalTime.now(FUSO_SP)
                hora = agora.format(formato)
                delay(((60 - agora.second) * 1000L - agora.nano / 1_000_000).coerceAtLeast(200))
            }
        }
    }
    Text(hora, style = estilo, modifier = modifier)
}

/** Escudo do time com a sigla como reserva (offline sem cache ou URL quebrada). */
@Composable
fun Escudo(url: String?, sigla: String, tamanho: Dp, modifier: Modifier = Modifier) {
    var carregou by remember(url) { mutableStateOf(false) }
    Box(modifier.size(tamanho), contentAlignment = Alignment.Center) {
        if (!carregou) {
            Box(
                Modifier.size(tamanho * 0.8f).clip(CircleShape).background(Color(0xFF3A4459)),
                contentAlignment = Alignment.Center,
            ) {
                Text(sigla.take(3), style = TextStyle(fontSize = (tamanho.value * 0.22f).sp, fontWeight = FontWeight.Bold, color = Cores.Texto))
            }
        }
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
                onSuccess = { carregou = true },
            )
        }
    }
}

/** Banner oficial do app; se o app não tiver banner, mostra ícone + nome. */
@Composable
fun ImagemDoApp(app: AppInfo, largura: Dp, altura: Dp, modifier: Modifier = Modifier) {
    val carregar = LocalImagensApps.current
    val densidade = LocalDensity.current
    val lPx = with(densidade) { largura.roundToPx() }
    val aPx = with(densidade) { altura.roundToPx() }
    val imagem by produceState<ImagemApp?>(null, app.pacote, lPx, aPx) { value = carregar(app, lPx, aPx) }
    val img = imagem
    Box(modifier.size(largura, altura).background(Color(0xFF2A3245)), contentAlignment = Alignment.Center) {
        when {
            img == null -> NomeDoApp(app.nome)
            img.ehBanner -> Image(img.bitmap, contentDescription = app.nome, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Image(img.bitmap, contentDescription = app.nome, modifier = Modifier.size(altura * 0.5f))
                Spacer(Modifier.height(2.dp))
                NomeDoApp(app.nome)
            }
        }
    }
}

@Composable
private fun NomeDoApp(nome: String) {
    Text(
        nome,
        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Cores.Texto, textAlign = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 6.dp),
    )
}
