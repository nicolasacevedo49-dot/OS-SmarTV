package br.com.paravoce.launcher.ui.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.paravoce.launcher.AppContainer
import br.com.paravoce.launcher.MarcadorInicio
import br.com.paravoce.launcher.data.apps.AppInfo
import br.com.paravoce.launcher.data.jogos.Jogo
import br.com.paravoce.launcher.data.jogos.OrigemJogos
import br.com.paravoce.launcher.data.sistema.AppsDeTransmissao
import br.com.paravoce.launcher.data.titulos.TipoTitulo
import br.com.paravoce.launcher.data.titulos.Titulo
import br.com.paravoce.launcher.data.titulos.TitulosException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URLEncoder

enum class Aba(val titulo: String) { SPFC("SPFC"), EXPLORAR("Explorar"), FILMES("Filmes"), SERIES("Séries") }

data class JogoNaTela(val jogo: Jogo, val canais: List<String>)

sealed interface EstadoTitulos {
    data object Carregando : EstadoTitulos
    /** Sem TMDB_API_KEY: a tela explica como configurar. */
    data object SemChave : EstadoTitulos
    data class Erro(val mensagem: String) : EstadoTitulos
    data class Pronto(val titulos: List<Titulo>, val aviso: String?) : EstadoTitulos
}

sealed interface EstadoJogos {
    data object Carregando : EstadoJogos
    data class Pronto(
        val jogos: List<JogoNaTela>,
        val origem: OrigemJogos,
        val atualizadoEmMs: Long?,
        val aviso: String?,
    ) : EstadoJogos
}

class InicioViewModel(private val c: AppContainer) : ViewModel() {

    private val _aba = MutableStateFlow(Aba.SPFC)
    val aba: StateFlow<Aba> = _aba.asStateFlow()

    private val _jogos = MutableStateFlow<EstadoJogos>(EstadoJogos.Carregando)
    val jogos: StateFlow<EstadoJogos> = _jogos.asStateFlow()

    private val _editando = MutableStateFlow(false)
    val editandoFavoritos: StateFlow<Boolean> = _editando.asStateFlow()

    /** Apps de TV instalados. Para de escutar instalações 5 s depois que a tela sai de vista. */
    val apps: StateFlow<List<AppInfo>> = c.apps.appsInstalados()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Apps do dock, na ordem salva, só os instalados. null = ainda carregando. */
    val favoritos: StateFlow<List<AppInfo>?> = combine(
        apps,
        flow { MarcadorInicio.aguardarPrimeiroFrame(); emitAll(c.favoritos.favoritos) },
    ) { instalados, pacotes ->
        val porPacote = instalados.associateBy { it.pacote }
        pacotes.mapNotNull { porPacote[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _voltarAoInicio = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Emite quando o botão Home é apertado com o app já aberto (foco volta ao destaque). */
    val voltarAoInicio: SharedFlow<Unit> = _voltarAoInicio

    private val _titulos = TipoTitulo.entries.associateWith { MutableStateFlow<EstadoTitulos>(EstadoTitulos.Carregando) }
    fun titulos(tipo: TipoTitulo): StateFlow<EstadoTitulos> = _titulos.getValue(tipo).asStateFlow()

    private val _mensagens = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val mensagens: SharedFlow<String> = _mensagens

    fun selecionarAba(aba: Aba) {
        _aba.value = aba
    }

    fun irParaInicio() {
        _editando.value = false
        _aba.value = Aba.SPFC
        _voltarAoInicio.tryEmit(Unit)
    }

    /**
     * Atualiza os jogos enquanto for chamada (a tela chama só quando está visível).
     * O repositório decide se vai à rede ou usa o cache; aqui só agendamos a próxima checagem.
     */
    suspend fun manterJogosAtualizados() {
        MarcadorInicio.aguardarPrimeiroFrame()
        while (true) {
            val resultado = c.jogos.proximosJogos()
            _jogos.value = EstadoJogos.Pronto(
                jogos = resultado.jogos.map { JogoNaTela(it, c.transmissoes.canais(it)) },
                origem = resultado.origem,
                atualizadoEmMs = resultado.atualizadoEmMs,
                aviso = resultado.aviso,
            )
            delay(c.jogos.proximaChecagemMs(resultado))
        }
    }

    fun abrirApp(app: AppInfo) {
        if (!c.apps.abrir(app)) _mensagens.tryEmit("Não foi possível abrir ${app.nome}")
    }

    /** Clique no card do jogo: abre o primeiro app de transmissão instalado. */
    fun abrirJogo(jogo: JogoNaTela) {
        val instalados = apps.value.map { it.pacote }.toSet()
        val pacote = AppsDeTransmissao.pacotesPara(jogo.canais).firstOrNull { it in instalados }
        when {
            jogo.canais.isEmpty() -> _mensagens.tryEmit("Transmissão ainda não confirmada")
            pacote == null -> _mensagens.tryEmit("Nenhum app de ${jogo.canais.joinToString(", ")} instalado")
            !c.apps.abrirPacote(pacote) -> _mensagens.tryEmit("Não foi possível abrir o app de transmissão")
        }
    }

    fun abrirEntradas() {
        if (!c.atalhos.abrirEntradas()) _mensagens.tryEmit("Seletor de entradas indisponível")
    }

    fun abrirRede() {
        if (!c.atalhos.abrirRede()) _mensagens.tryEmit("Configurações de rede indisponíveis")
    }

    fun abrirProgramacao() {
        if (!c.atalhos.abrirProgramacao()) _mensagens.tryEmit("Temporizador indisponível")
    }

    fun abrirConfiguracoes() {
        if (!c.atalhos.abrirConfiguracoes()) _mensagens.tryEmit("Configurações indisponíveis")
    }

    // ---- Filmes e séries (TMDB) ----

    /** Chamado quando a aba fica visível; o repositório usa o cache se ainda estiver válido. */
    fun carregarTitulos(tipo: TipoTitulo) {
        val estado = _titulos.getValue(tipo)
        if (!c.titulos.configurado) {
            estado.value = EstadoTitulos.SemChave
            return
        }
        viewModelScope.launch {
            try {
                val r = c.titulos.emAlta(tipo)
                estado.value = EstadoTitulos.Pronto(r.titulos, r.aviso)
            } catch (e: TitulosException) {
                if (estado.value !is EstadoTitulos.Pronto) estado.value = EstadoTitulos.Erro(e.message ?: "erro desconhecido")
            }
        }
    }

    /**
     * Abre o primeiro app instalado onde o título está disponível no Brasil. Só o YouTube aceita
     * abrir já na busca; nos outros (Netflix, Prime...) abrimos o app e avisamos o nome para buscar.
     */
    fun abrirTitulo(titulo: Titulo) {
        viewModelScope.launch {
            val provedores = try {
                c.titulos.ondeAssistir(titulo)
            } catch (e: TitulosException) {
                _mensagens.tryEmit("Não deu para ver onde assistir: ${e.message}")
                return@launch
            }
            if (provedores.isEmpty()) {
                _mensagens.tryEmit("“${titulo.nome}” não está em streaming no Brasil agora")
                return@launch
            }
            val instalados = apps.value.map { it.pacote }.toSet()
            for (p in provedores) {
                val pacote = AppsDeTransmissao.pacotesPara(listOf(p.nome)).firstOrNull { it in instalados } ?: continue
                if (pacote == AppsDeTransmissao.YOUTUBE) {
                    val busca = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(titulo.nome, "UTF-8")
                    if (c.apps.abrirLink(busca, pacote)) return@launch
                }
                if (c.apps.abrirPacote(pacote)) {
                    _mensagens.tryEmit("${p.nome}: busque por “${titulo.nome}”")
                    return@launch
                }
            }
            _mensagens.tryEmit("Disponível em ${provedores.take(3).joinToString { it.nome }} (app não instalado)")
        }
    }

    // ---- Edição do dock ----

    fun editarFavoritos(abrir: Boolean) {
        _editando.value = abrir
    }

    private fun atuais() = favoritos.value.orEmpty().map { it.pacote }

    fun adicionarFavorito(app: AppInfo) = salvar(atuais() + app.pacote)

    fun removerFavorito(app: AppInfo) = salvar(atuais() - app.pacote)

    fun moverFavorito(app: AppInfo, deslocamento: Int) {
        val lista = atuais().toMutableList()
        val de = lista.indexOf(app.pacote)
        val para = (de + deslocamento).coerceIn(0, lista.lastIndex)
        if (de < 0 || de == para) return
        lista.add(para, lista.removeAt(de))
        salvar(lista)
    }

    fun restaurarFavoritosPadrao() {
        viewModelScope.launch { c.favoritos.restaurarPadrao() }
    }

    private fun salvar(pacotes: List<String>) {
        viewModelScope.launch { c.favoritos.salvar(pacotes) }
    }

    companion object {
        fun fabrica(c: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { InicioViewModel(c) }
        }
    }
}
