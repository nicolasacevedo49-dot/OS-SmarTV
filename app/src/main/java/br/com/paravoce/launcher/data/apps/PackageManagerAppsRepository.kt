package br.com.paravoce.launcher.data.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import br.com.paravoce.launcher.MarcadorInicio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Collator
import java.util.Locale

/**
 * Apps via PackageManager. Ler o nome (label) ou o banner de um app obriga o Android a abrir
 * os recursos do APK dele (~20–70 ms cada nesta TV). Por isso guardamos em disco a lista com
 * os nomes e os banners já redimensionados; só o que mudou (versão nova) é relido.
 */
class PackageManagerAppsRepository(
    private val context: Context,
    private val json: Json,
) : AppsRepository {

    private val pm: PackageManager = context.packageManager
    private val arquivoLista = File(context.filesDir, "apps-cache.json")
    private val pastaImagens = File(context.cacheDir, "banners")

    // Bitmaps pequenos (tamanho do tile); ~4 MB cobre dezenas de apps.
    private val cacheImagens = object : LruCache<String, ImagemApp>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImagemApp) = value.bitmap.width * value.bitmap.height * 4
    }

    override fun appsInstalados(): Flow<List<AppInfo>> = callbackFlow {
        // Não disputa CPU com o primeiro frame da tela.
        MarcadorInicio.aguardarPrimeiroFrame()
        lerCacheLista()?.let { trySend(it) }
        trySend(listar())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                trySend(listar())
            }
        }
        val filtro = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filtro)
        awaitClose { context.unregisterReceiver(receiver) }
    }.conflate().distinctUntilChanged().flowOn(Dispatchers.IO)

    private fun listar(): List<AppInfo> {
        val anteriores = (lerCacheLista() ?: emptyList()).associateBy { it.pacote }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply { strength = Collator.PRIMARY }
        val lista = pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { ri ->
                val pacote = ri.activityInfo.packageName
                val componente = ComponentName(pacote, ri.activityInfo.name)
                val versao = versaoDe(pacote)
                val antigo = anteriores[pacote]
                // Nome só é relido (caro) se o app é novo ou foi atualizado.
                val nome = if (antigo != null && antigo.versao == versao && antigo.componente == componente) antigo.nome
                else ri.loadLabel(pm).toString().trim()
                AppInfo(pacote, nome, componente, versao)
            }
            .sortedWith { a, b -> collator.compare(a.nome, b.nome) }
            .toList()
        salvarCacheLista(lista)
        return lista
    }

    private fun versaoDe(pacote: String): Long = try {
        pm.getPackageInfo(pacote, 0).lastUpdateTime
    } catch (e: PackageManager.NameNotFoundException) {
        0L
    }

    @Synchronized
    private fun lerCacheLista(): List<AppInfo>? = try {
        if (!arquivoLista.exists()) null
        else json.decodeFromString<List<AppSalvo>>(arquivoLista.readText()).map {
            AppInfo(it.pacote, it.nome, ComponentName(it.pacote, it.classe), it.versao)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Cache de apps ilegível: ${e.javaClass.simpleName}")
        null
    }

    @Synchronized
    private fun salvarCacheLista(lista: List<AppInfo>) {
        try {
            val salvos = lista.map { AppSalvo(it.pacote, it.nome, it.componente.className, it.versao) }
            val tmp = File(arquivoLista.path + ".tmp")
            tmp.writeText(json.encodeToString(salvos))
            tmp.renameTo(arquivoLista)
        } catch (e: Exception) {
            Log.w(TAG, "Não salvou cache de apps: ${e.javaClass.simpleName}")
        }
    }

    override suspend fun imagem(app: AppInfo, larguraPx: Int, alturaPx: Int): ImagemApp? {
        val chave = "${app.pacote}_${app.versao}_${larguraPx}x$alturaPx"
        cacheImagens.get(chave)?.let { return it }
        return withContext(Dispatchers.IO) {
            (lerImagemDoDisco(chave) ?: renderizar(app, larguraPx, alturaPx)?.also { salvarImagemNoDisco(chave, it) })
                ?.let { (bitmap, ehBanner) -> ImagemApp(bitmap.asImageBitmap(), ehBanner) }
                ?.also { cacheImagens.put(chave, it) }
        }
    }

    /** Banner (ou ícone, se o app não tiver banner) desenhado no tamanho exato do tile. */
    private fun renderizar(app: AppInfo, larguraPx: Int, alturaPx: Int): Pair<Bitmap, Boolean>? = try {
        val banner = pm.getActivityBanner(app.componente) ?: pm.getApplicationBanner(app.pacote)
        if (banner != null) {
            desenhar(banner, larguraPx, alturaPx) to true
        } else {
            val lado = minOf(larguraPx, alturaPx)
            desenhar(pm.getActivityIcon(app.componente), lado, lado) to false
        }
    } catch (e: Exception) {
        Log.w(TAG, "Sem imagem para ${app.pacote}: ${e.javaClass.simpleName}")
        null
    }

    private fun lerImagemDoDisco(chave: String): Pair<Bitmap, Boolean>? {
        for (tipo in listOf("b", "i")) {
            val arq = File(pastaImagens, "${chave}_$tipo.png")
            if (arq.exists()) BitmapFactory.decodeFile(arq.path)?.let { return it to (tipo == "b") }
        }
        return null
    }

    private fun salvarImagemNoDisco(chave: String, imagem: Pair<Bitmap, Boolean>) {
        try {
            pastaImagens.mkdirs()
            // Remove versões antigas do mesmo app (atualizado) para a pasta não crescer.
            val pacote = chave.substringBefore('_')
            pastaImagens.listFiles { f -> f.name.startsWith(pacote + "_") && !f.name.startsWith(chave) }?.forEach { it.delete() }
            File(pastaImagens, "${chave}_${if (imagem.second) "b" else "i"}.png").outputStream().use {
                imagem.first.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Não salvou imagem de $chave: ${e.javaClass.simpleName}")
        }
    }

    private fun desenhar(drawable: Drawable, largura: Int, altura: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(largura.coerceAtLeast(1), altura.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    override fun abrir(app: AppInfo): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .setComponent(app.componente)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return iniciar(intent) || abrirPacote(app.pacote)
    }

    override fun abrirPacote(pacote: String): Boolean {
        val intent = (pm.getLeanbackLaunchIntentForPackage(pacote) ?: pm.getLaunchIntentForPackage(pacote))
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            ?: return false
        return iniciar(intent)
    }

    override fun abrirLink(url: String, pacote: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(pacote).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent.resolveActivity(pm) != null && iniciar(intent)
    }

    private fun iniciar(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Não abriu ${intent.component ?: intent.`package`}: ${e.javaClass.simpleName}")
        false
    }

    @Serializable
    private data class AppSalvo(val pacote: String, val nome: String, val classe: String, val versao: Long)

    private companion object {
        const val TAG = "ParaVoce/Apps"
    }
}
