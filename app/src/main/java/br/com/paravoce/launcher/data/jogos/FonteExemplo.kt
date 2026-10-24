package br.com.paravoce.launcher.data.jogos

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Jogos de EXEMPLO (os mesmos da imagem de referência), usados quando não há chave da API
 * ou quando a API falha e ainda não existe cache. A tela avisa que são exemplos.
 * As datas são deslocadas para sempre ficarem no futuro próximo.
 */
object FonteExemplo {

    private const val ESCUDO = "https://crests.football-data.org/%d.png"
    private val SAO_PAULO = Time(1776, "São Paulo", ESCUDO.format(1776), "SAO")
    private val MIRASSOL = Time(4364, "Mirassol", ESCUDO.format(4364), "MIR")
    private val BAHIA = Time(1777, "Bahia", ESCUDO.format(1777), "BAH")
    private val CORINTHIANS = Time(1779, "Corinthians", ESCUDO.format(1779), "COR")

    fun jogos(agoraMs: Long): List<Jogo> {
        val hoje = dataLocal(agoraMs)
        // Mantém o jogo de "hoje" às 16:30 só se ainda não passou; senão empurra um dia.
        val primeiro = if (inicio(hoje, 16, 30) > agoraMs) hoje else hoje.plusDays(1)
        val dias = ChronoUnit.DAYS.between(LocalDate.of(2026, 10, 24), primeiro)
        fun dia(d: Int, m: Int) = LocalDate.of(2026, m, d).plusDays(dias)
        return listOf(
            Jogo(1, inicio(dia(24, 10), 16, 30), MIRASSOL, SAO_PAULO, "Brasileirão", StatusJogo.AGENDADO),
            Jogo(2, inicio(dia(28, 10), 21, 30), BAHIA, SAO_PAULO, "Brasileirão", StatusJogo.AGENDADO),
            Jogo(3, inicio(dia(4, 11), 21, 30), SAO_PAULO, CORINTHIANS, "Brasileirão", StatusJogo.AGENDADO),
        )
    }

    private fun inicio(data: LocalDate, h: Int, m: Int) =
        data.atTime(LocalTime.of(h, m)).atZone(FUSO_SP).toInstant().toEpochMilli()
}
