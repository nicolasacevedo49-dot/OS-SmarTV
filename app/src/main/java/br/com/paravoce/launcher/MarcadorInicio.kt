package br.com.paravoce.launcher

import android.os.Process
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CompletableDeferred

/**
 * Marca, no logcat (tag ParaVoce/Inicio), quanto tempo cada etapa da abertura levou
 * desde o início do processo. Custo desprezível; usado para docs/PERFORMANCE.md:
 *   adb logcat -s ParaVoce/Inicio
 */
object MarcadorInicio {
    private var jaMarcouPrimeiroFrame = false
    private val primeiroFrameDesenhado = CompletableDeferred<Unit>()

    /** Trabalho que não aparece no primeiro frame espera por ele (menos disputa de CPU na abertura). */
    suspend fun aguardarPrimeiroFrame() = primeiroFrameDesenhado.await()

    fun marcar(etapa: String) {
        Log.i("ParaVoce/Inicio", "$etapa: +${SystemClock.uptimeMillis() - Process.getStartUptimeMillis()} ms")
    }

    fun primeiroFrame() {
        if (jaMarcouPrimeiroFrame) return
        jaMarcouPrimeiroFrame = true
        marcar("primeiro frame desenhado")
        primeiroFrameDesenhado.complete(Unit)
    }
}
