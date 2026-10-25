package br.com.paravoce.launcher.ui.inicio

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import br.com.paravoce.launcher.MarcadorInicio
import br.com.paravoce.launcher.data.jogos.OrigemJogos
import br.com.paravoce.launcher.data.titulos.TipoTitulo
import br.com.paravoce.launcher.ui.titulos.AbaTitulos
import br.com.paravoce.launcher.ui.comum.LocalFocavel
import br.com.paravoce.launcher.ui.dock.Dock
import br.com.paravoce.launcher.ui.dock.EditorFavoritos
import br.com.paravoce.launcher.ui.explorar.AbaExplorar
import br.com.paravoce.launcher.ui.spfc.AbaSpfc
import br.com.paravoce.launcher.ui.spfc.Formatacao
import br.com.paravoce.launcher.ui.tema.Gradientes
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay

@Composable
fun TelaInicial(vm: InicioViewModel, ehLauncherPadrao: () -> Boolean, sair: () -> Unit) {
    val aba by vm.aba.collectAsStateWithLifecycle()
    val jogos by vm.jogos.collectAsStateWithLifecycle()
    val favoritos by vm.favoritos.collectAsStateWithLifecycle()
    val editando by vm.editandoFavoritos.collectAsStateWithLifecycle()
    val focoDestaque = remember { FocusRequester() }
    val focoLapis = remember { FocusRequester() }
    val focoInicialFeito = remember { booleanArrayOf(false) }
    // Um requester por aba: "cima" a partir do conteúdo vai direto para a aba selecionada.
    val focoAbas = remember { Aba.entries.associateWith { FocusRequester() } }
    val focoAbaAtual = focoAbas.getValue(aba)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val contexto = LocalContext.current

    // Jogos só são atualizados com a tela visível: nada roda em segundo plano.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.manterJogosAtualizados() }
    }
    LaunchedEffect(Unit) {
        vm.mensagens.collect { Toast.makeText(contexto, it, Toast.LENGTH_SHORT).show() }
    }
    // Foco inicial no card de destaque; e de novo sempre que o botão Home é apertado.
    LaunchedEffect(Unit) { pedirFoco(focoDestaque) }
    LaunchedEffect(Unit) { vm.voltarAoInicio.collect { pedirFoco(focoDestaque) } }
    // Monta o Explorar escondido alguns segundos depois da abertura (tempo ocioso),
    // para a primeira troca de aba não engasgar.
    var preMontarExplorar by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        MarcadorInicio.aguardarPrimeiroFrame()
        delay(4_000)
        preMontarExplorar = true
    }
    var estavaEditando by remember { mutableStateOf(false) }
    LaunchedEffect(editando) {
        if (!editando && estavaEditando) pedirFoco(focoLapis)
        estavaEditando = editando
    }

    BackHandler {
        when {
            editando -> vm.editarFavoritos(false)
            aba != Aba.SPFC -> vm.irParaInicio()
            ehLauncherPadrao() -> Unit // launcher não "fecha" com Voltar
            else -> sair()
        }
    }

    if (editando) {
        val apps by vm.apps.collectAsStateWithLifecycle()
        EditorFavoritos(
            favoritos = favoritos.orEmpty(),
            todos = apps,
            onAdicionar = vm::adicionarFavorito,
            onRemover = vm::removerFavorito,
            onMover = vm::moverFavorito,
            onRestaurarPadrao = vm::restaurarFavoritosPadrao,
            onFechar = { vm.editarFavoritos(false) },
        )
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Gradientes.Fundo)
            // Na abertura o Compose daria o foco ao primeiro item da tela (aba SPFC);
            // redirecionamos para o card de destaque — só nessa primeira vez.
            .focusProperties {
                onEnter = {
                    if (!focoInicialFeito[0] && aba == Aba.SPFC) {
                        focoInicialFeito[0] = true
                        focoDestaque.requestFocus()
                    }
                }
            }
            .focusGroup(),
    ) {
        // Margem de segurança de overscan: ~5% (48dp nas laterais, 27dp em cima e embaixo).
        Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 27.dp)) {
            Cabecalho(
                aba = aba,
                onAba = vm::selecionarAba,
                onEntradas = vm::abrirEntradas,
                onRede = vm::abrirRede,
                onConfiguracoes = vm::abrirConfiguracoes,
                onProgramar = vm::abrirProgramacao,
                status = if (aba == Aba.SPFC) textoStatus(jogos) else null,
                focoAbas = focoAbas,
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 16.dp, bottom = 18.dp)) {
                AbaMantida(aba == Aba.SPFC) { AbaSpfc(jogos, focoDestaque, vm::abrirJogo, focoAbaAtual) }
                AbaMantida(aba == Aba.EXPLORAR, montarAntes = preMontarExplorar) {
                    val apps by vm.apps.collectAsStateWithLifecycle()
                    AbaExplorar(apps, vm::abrirApp, focoAbaAtual)
                }
                AbaMantida(aba == Aba.FILMES) { AbaDeTitulos(vm, TipoTitulo.FILME, focoAbaAtual) }
                AbaMantida(aba == Aba.SERIES) { AbaDeTitulos(vm, TipoTitulo.SERIE, focoAbaAtual) }
            }
            Dock(favoritos, vm::abrirApp, { vm.editarFavoritos(true) }, focoLapis = focoLapis)
        }
    }
}

/**
 * Mantém a aba montada depois da primeira visita: trocar de aba vira só mostrar/esconder,
 * em vez de destruir e recriar a tela (que custava um frame de ~300 ms nesta TV).
 * Escondida, a aba não é desenhada (alpha 0) e nada nela recebe foco.
 */
@Composable
private fun AbaMantida(visivel: Boolean, montarAntes: Boolean = false, conteudo: @Composable () -> Unit) {
    val jaMontada = remember { BooleanArray(1) }
    if (visivel || montarAntes) jaMontada[0] = true
    if (!jaMontada[0]) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (visivel) 1f else 0f }) {
        CompositionLocalProvider(LocalFocavel provides visivel) { conteudo() }
    }
}

/** Carrega (ou revalida o cache) toda vez que a aba fica visível. */
@Composable
private fun AbaDeTitulos(vm: InicioViewModel, tipo: TipoTitulo, focoAbas: FocusRequester) {
    val visivel = LocalFocavel.current
    LaunchedEffect(visivel) { if (visivel) vm.carregarTitulos(tipo) }
    val estado by vm.titulos(tipo).collectAsStateWithLifecycle()
    AbaTitulos(tipo, estado, vm::abrirTitulo, focoAbas)
}

/** O alvo pode ainda não estar na tela (troca de aba); tenta por alguns frames. */
private suspend fun pedirFoco(requester: FocusRequester) {
    repeat(5) {
        awaitFrame()
        if (runCatching { requester.requestFocus() }.isSuccess) return
    }
}

private fun textoStatus(estado: EstadoJogos): String? {
    val pronto = estado as? EstadoJogos.Pronto ?: return null
    val quando = pronto.atualizadoEmMs?.let { "${Formatacao.data(it)} ${Formatacao.hora(it)}" }
    return when (pronto.origem) {
        OrigemJogos.EXEMPLO -> pronto.aviso?.replaceFirstChar { it.uppercase() } ?: "Jogos de exemplo"
        OrigemJogos.CACHE -> if (pronto.aviso != null) "Offline · jogos de $quando" else "Atualizado em $quando"
        OrigemJogos.REDE -> "Atualizado em $quando"
    }
}
