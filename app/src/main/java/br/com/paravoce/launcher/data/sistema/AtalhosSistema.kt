package br.com.paravoce.launcher.data.sistema

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log

/** Atalhos do topo da tela: Entradas (HDMI), rede e configurações. */
class AtalhosSistema(private val context: Context) {

    /**
     * Seletor de fontes. Na TCL deste projeto quem responde é com.tcl.sourcemananger
     * (sim, com "nn"). Chamamos ele explicitamente porque o launcher Google também
     * responde a VIEW_INPUTS e, se os dois estiverem ativos, o Android mostraria um "abrir com".
     */
    fun abrirEntradas(): Boolean = tentar(
        Intent(ACAO_ENTRADAS).setComponent(ComponentName("com.tcl.sourcemananger", "com.tcl.sourcemanager.MainActivity")),
        Intent(ACAO_ENTRADAS).takeIf { umUnicoHandler(it) },
        Intent(ACAO_ENTRADAS).setComponent(ComponentName("com.google.android.tvlauncher", "com.google.android.tvlauncher.inputs.InputsPanelActivity")),
        Intent(ACAO_ENTRADAS),
    )

    // CLEAR_TASK: sem isso o Android traz de volta a última tela aberta no app Configurações
    // (visto na TV: abria "Status" em vez da tela principal).
    fun abrirRede(): Boolean = tentar(
        Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
        Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )

    /**
     * "Programar a TV": tela Protetor de tela das Configurações, onde fica o Temporizador
     * (desligamento programado). Nesta TV ela não responde à intent padrão ACTION_DREAM_SETTINGS,
     * só ao componente explícito (exportado) DaydreamActivity.
     */
    fun abrirProgramacao(): Boolean = tentar(
        Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.device.display.daydream.DaydreamActivity"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
        Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )

    fun abrirConfiguracoes(): Boolean = tentar(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))

    private fun umUnicoHandler(intent: Intent): Boolean =
        context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .count { it.activityInfo.packageName != context.packageName } == 1

    private fun tentar(vararg intents: Intent?): Boolean {
        for (intent in intents.filterNotNull()) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) == null) continue
            try {
                context.startActivity(intent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Falhou ${intent.action} ${intent.component}: ${e.javaClass.simpleName}")
            }
        }
        return false
    }

    private companion object {
        const val TAG = "ParaVoce/Atalhos"
        const val ACAO_ENTRADAS = "com.android.tv.action.VIEW_INPUTS"
    }
}
