package br.ufes.appufes.dominio

import java.time.LocalDate

/**
 * Estima o tema de cada aula a partir dos tópicos do plano de ensino (em ordem, com as horas de cada um).
 * O plano raramente traz cronograma com datas, então as horas dos tópicos são esticadas ou encolhidas
 * para caber nas horas de aula que existem de fato, e cada aula recebe o(s) tópico(s) daquele trecho.
 */
object TemasDasAulas {
    /** [horasTopicos]: horas de cada tópico (nulo = sem horas no plano). [aulas]: data e horas de cada aula que acontece. */
    fun distribuir(horasTopicos: List<Int?>, aulas: List<Pair<LocalDate, Int>>): Map<LocalDate, List<Int>> {
        if (horasTopicos.isEmpty() || aulas.isEmpty()) return emptyMap()
        val conhecidas = horasTopicos.filterNotNull().filter { it > 0 }
        val padrao = if (conhecidas.isEmpty()) 1.0 else conhecidas.average()
        val pesos = horasTopicos.map { h -> h?.takeIf { it > 0 }?.toDouble() ?: padrao }
        // Hora de cada aula = máx(1, unidades); vários horários no mesmo dia somam.
        val porDia = aulas.groupBy({ it.first }, { maxOf(1, it.second) }).mapValues { it.value.sum() }.toSortedMap()
        val escala = porDia.values.sum() / pesos.sum()
        val fins = pesos.runningReduce(Double::plus).map { it * escala }
        val resultado = linkedMapOf<LocalDate, List<Int>>()
        var t = 0.0
        val eps = 1e-9
        for ((dia, horas) in porDia) {
            val ini = t; val fim = t + horas
            resultado[dia] = horasTopicos.indices.filter { i ->
                val comeco = if (i == 0) 0.0 else fins[i - 1]
                comeco < fim - eps && fins[i] > ini + eps
            }
            t = fim
        }
        return resultado
    }
}
