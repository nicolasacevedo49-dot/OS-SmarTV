package br.com.paravoce.launcher.data.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

class PackageManagerAppsRepository(private val context: Context) : AppsRepository {

    private val pm: PackageManager = context.packageManager

    // Bitmaps pequenos (tamanho do tile); ~4 MB cobre dezenas de apps.
    private val cacheImagens = object : LruCache<String, ImagemApp>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImagemApp) = value.bitmap.width * value.bitmap.height * 4
    }

    override fun appsInstalados(): Flow<List<AppInfo>> = callbackFlow {
        trySend(listar())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                intent.data?.schemeSpecificPart?.let { pacote ->
                    cacheImagens.snapshot().keys.filter { it.startsWith("$pacote|") }.forEach { cacheImagens.remove(it) }
                }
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
    }.conflate().flowOn(Dispatchers.IO)

    private fun listar(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply { strength = Collator.PRIMARY }
        return pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                AppInfo(
                    pacote = it.activityInfo.packageName,
                    nome = it.loadLabel(pm).toString().trim(),
                    componente = ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                )
            }
            .distinctBy { it.pacote }
            .sortedWith { a, b -> collator.compare(a.nome, b.nome) }
            .toList()
    }

    override suspend fun imagem(app: AppInfo, larguraPx: Int, alturaPx: Int): ImagemApp? {
        val chave = "${app.pacote}|$larguraPx|$alturaPx"
        cacheImagens.get(chave)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val banner = pm.getActivityBanner(app.componente) ?: pm.getApplicationBanner(app.pacote)
                val imagem = if (banner != null) {
                    ImagemApp(desenhar(banner, larguraPx, alturaPx).asImageBitmap(), ehBanner = true)
                } else {
                    val icone = pm.getActivityIcon(app.componente)
                    val lado = minOf(larguraPx, alturaPx)
                    ImagemApp(desenhar(icone, lado, lado).asImageBitmap(), ehBanner = false)
                }
                cacheImagens.put(chave, imagem)
                imagem
            } catch (e: Exception) {
                Log.w(TAG, "Sem imagem para ${app.pacote}: ${e.javaClass.simpleName}")
                null
            }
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

    private fun iniciar(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Não abriu ${intent.component ?: intent.`package`}: ${e.javaClass.simpleName}")
        false
    }

    private companion object {
        const val TAG = "ParaVoce/Apps"
    }
}
