package br.ufes.appufes.dominio

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Avisos da tela inicial que não dependem das matérias: prazos de matrícula e trancamento, e Drive parado. */
object AvisosPrazos {
    class Aviso(val quando: String, val titulo: String, val texto: String)

    private fun ehMatriculaOuTrancamento(e: CalendarioUfes.Evento) =
        e.tipo == CalendarioUfes.Tipo.PRAZO && listOf("matrícula", "trancamento").any { e.nome.contains(it, ignoreCase = true) }

    /** Prazos abertos hoje ou que abrem em até [antecedencia] dias. */
    fun prazos(hoje: LocalDate, eventos: List<CalendarioUfes.Evento> = CalendarioUfes.eventos, antecedencia: Long = 7): List<Aviso> =
        eventos.filter { ehMatriculaOuTrancamento(it) && it.fim >= hoje && ChronoUnit.DAYS.between(hoje, it.inicio) <= antecedencia }
            .sortedBy { it.fim }.map { e ->
                val ate = ChronoUnit.DAYS.between(hoje, e.fim)
                val aberto = e.inicio <= hoje
                val nome = e.nome.substringBefore(" (Portal")
                val texto = when {
                    !aberto -> "$nome começa em ${ChronoUnit.DAYS.between(hoje, e.inicio)} dia(s)"
                    ate == 0L -> "Último dia: $nome"
                    ate == 1L -> "$nome termina amanhã"
                    else -> "$nome vai até %02d/%02d".format(e.fim.dayOfMonth, e.fim.monthValue)
                }
                Aviso(if (!aberto) "em breve" else if (ate <= 1) "prazo\nfinal" else "aberto", "Prazo da UFES", texto)
            }

    /** Dias sem sincronizar com o Drive, se a sincronização está ligada e passou de [limiteDias]. */
    fun driveParado(ativo: Boolean, ultimaEmMs: Long?, agoraMs: Long, limiteDias: Int = 3): Int? {
        if (!ativo || ultimaEmMs == null) return null
        val dias = ((agoraMs - ultimaEmMs) / 86_400_000L).toInt()
        return dias.takeIf { it >= limiteDias }
    }
}
