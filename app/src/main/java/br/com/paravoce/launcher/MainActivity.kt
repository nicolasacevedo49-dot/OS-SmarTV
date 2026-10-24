package br.com.paravoce.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import br.com.paravoce.launcher.ui.comum.LocalImagensApps
import br.com.paravoce.launcher.ui.inicio.InicioViewModel
import br.com.paravoce.launcher.ui.inicio.TelaInicial
import br.com.paravoce.launcher.ui.tema.TemaParaVoce

class MainActivity : ComponentActivity() {

    private val container by lazy { (application as ParaVoceApp).container }
    private val vm: InicioViewModel by viewModels { InicioViewModel.fabrica(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TemaParaVoce {
                CompositionLocalProvider(LocalImagensApps provides container.apps::imagem) {
                    TelaInicial(vm, ehLauncherPadrao = ::ehLauncherPadrao, sair = ::finish)
                }
            }
        }
    }

    /** singleTask: o botão Home com o app já aberto chega aqui. Volta para a aba inicial. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) vm.irParaInicio()
    }

    private fun ehLauncherPadrao(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }
}
