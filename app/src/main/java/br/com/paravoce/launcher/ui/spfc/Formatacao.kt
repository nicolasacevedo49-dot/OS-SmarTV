package br.com.paravoce.launcher.ui.spfc

import br.com.paravoce.launcher.data.jogos.FUSO_SP
import java.time.DayOfWeek
import java.time.Instant
import java.time.format.DateTimeFormatter

/** Formatos fixos em pt-BR, sem depender dos dados de localidade do aparelho. */
object Formatacao {
    private val DIAS = mapOf(
        DayOfWeek.MONDAY to "seg.", DayOfWeek.TUESDAY to "ter.", DayOfWeek.WEDNESDAY to "qua.",
        DayOfWeek.THURSDAY to "qui.", DayOfWeek.FRIDAY to "sex.", DayOfWeek.SATURDAY to "sáb.",
        DayOfWeek.SUNDAY to "dom.",
    )
    private val DIA_MES = DateTimeFormatter.ofPattern("dd/MM")
    private val HORA = DateTimeFormatter.ofPattern("HH:mm")
    private const val ESPACO_INSEPARAVEL = ' '

    /** "sáb., 24/10" */
    fun data(epochMs: Long): String {
        val z = Instant.ofEpochMilli(epochMs).atZone(FUSO_SP)
        return "${DIAS.getValue(z.dayOfWeek)}, ${z.format(DIA_MES)}"
    }

    /** "16:30" */
    fun hora(epochMs: Long): String = Instant.ofEpochMilli(epochMs).atZone(FUSO_SP).format(HORA)

    /** "Premiere, Globo, Ge TV" — cada nome fica inteiro na mesma linha ("Ge TV" não quebra). */
    fun canais(canais: List<String>): String =
        if (canais.isEmpty()) "Transmissão a confirmar"
        else canais.joinToString(", ") { it.trim().replace(' ', ESPACO_INSEPARAVEL) }
}
