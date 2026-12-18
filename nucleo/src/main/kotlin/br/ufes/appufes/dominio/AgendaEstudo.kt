package br.ufes.appufes.dominio

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Agenda de estudo automática: espalha horas de estudo nos dias antes de cada avaliação.
 * Horas por avaliação: prova 6 h, outras 3 h, vezes (0,75 + dificuldade). Dificuldade 0 a 1 (quanto precisa tirar).
 * Janela: 7 dias antes de prova, 4 antes das outras. Cada hora vai para o dia da janela com mais folga
 * (empate: o mais perto da avaliação), sem passar de [horasPorDia]. O que não couber fica em [Plano.semEspaco].
 */
object AgendaEstudo {
    data class Alvo(val materia: String, val avaliacao: String, val tipo: TipoAvaliacao, val data: LocalDate, val dificuldade: Double)
    data class Bloco(val dia: LocalDate, val materia: String, val avaliacao: String, val horas: Int, val data: LocalDate) {
        val faltamDias get() = ChronoUnit.DAYS.between(dia, data).toInt()
    }
    data class Plano(val blocos: List<Bloco>, val semEspaco: Map<String, Int>)

    fun horasNecessarias(a: Alvo): Int {
        val base = if (a.tipo == TipoAvaliacao.PROVA) 6.0 else 3.0
        return Math.round(base * (0.75 + a.dificuldade.coerceIn(0.0, 1.0))).toInt().coerceAtLeast(1)
    }

    /** Dificuldade pela nota que falta tirar (0 a 10); sem informação, 0,6. */
    fun dificuldade(necessaria: java.math.BigDecimal?): Double = necessaria?.toDouble()?.div(10)?.coerceIn(0.2, 1.0) ?: 0.6

    fun montar(hoje: LocalDate, alvos: List<Alvo>, horasPorDia: Int = 3, horizonte: Long = 14): Plano {
        val livre = mutableMapOf<LocalDate, Int>()
        val horas = mutableMapOf<Pair<LocalDate, Alvo>, Int>()
        val semEspaco = mutableMapOf<String, Int>()
        alvos.filter { !it.data.isBefore(hoje) && ChronoUnit.DAYS.between(hoje, it.data) <= horizonte }.sortedBy { it.data }.forEach { a ->
            val janela = if (a.tipo == TipoAvaliacao.PROVA) 7L else 4L
            val inicio = maxOf(hoje, a.data.minusDays(janela))
            // Estuda até a véspera; se a avaliação é hoje, só hoje.
            val fim = if (a.data == hoje) hoje else a.data.minusDays(1)
            val dias = generateSequence(inicio) { it.plusDays(1) }.takeWhile { !it.isAfter(fim) }.toList()
            repeat(horasNecessarias(a)) {
                val dia = dias.filter { (livre[it] ?: horasPorDia) > 0 }.maxWithOrNull(compareBy<LocalDate>({ livre[it] ?: horasPorDia }, { it }))
                if (dia == null) semEspaco.merge("${a.avaliacao} de ${a.materia}", 1, Int::plus)
                else {
                    livre[dia] = (livre[dia] ?: horasPorDia) - 1
                    horas.merge(dia to a, 1, Int::plus)
                }
            }
        }
        val blocos = horas.map { (k, h) -> Bloco(k.first, k.second.materia, k.second.avaliacao, h, k.second.data) }
            .sortedWith(compareBy({ it.dia }, { it.data }, { it.materia }))
        return Plano(blocos, semEspaco)
    }
}
