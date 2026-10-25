package br.com.paravoce.launcher.data.apps

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.Flow

/** Um app que pode ser aberto pela TV (tem atividade LEANBACK_LAUNCHER). */
data class AppInfo(
    val pacote: String,
    val nome: String,
    val componente: ComponentName,
    /** Momento da última instalação/atualização: invalida os caches de nome e banner. */
    val versao: Long = 0,
)

/** Imagem do tile: banner oficial do app ou, se não houver, o ícone. */
data class ImagemApp(val bitmap: ImageBitmap, val ehBanner: Boolean)

interface AppsRepository {
    /** Apps de TV instalados, em ordem alfabética. Emite de novo quando um app é instalado/removido. */
    fun appsInstalados(): Flow<List<AppInfo>>

    /** Banner (ou ícone) já redimensionado para o tamanho exibido. Fica em cache na memória. */
    suspend fun imagem(app: AppInfo, larguraPx: Int, alturaPx: Int): ImagemApp?

    /** Abre o app. Retorna false se não foi possível. */
    fun abrir(app: AppInfo): Boolean

    /** Abre o app pelo nome do pacote, se estiver instalado. */
    fun abrirPacote(pacote: String): Boolean

    /** Abre um link (deep link) dentro de um app específico. */
    fun abrirLink(url: String, pacote: String): Boolean
}
