package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TemasDasAulasTest {
    private val d0 = LocalDate.of(2027, 3, 1)
    private fun aulas(n: Int, h: Int = 2) = (0 until n).map { d0.plusDays(it * 2L) to h }

    @Test fun horasBatemComAsAulas() {
        // 4 h + 2 h em três aulas de 2 h: aula 1 e 2 no tópico 0, aula 3 no tópico 1.
        val r = distribuir(listOf(4, 2), aulas(3))
        assertEquals(listOf(listOf(0), listOf(0), listOf(1)), r.values.toList())
    }

    @Test fun aulaQueCruzaDoisTopicos() {
        val r = distribuir(listOf(3, 3), aulas(3))
        assertEquals(listOf(0, 1), r.getValue(d0.plusDays(2)))
    }

    @Test fun planoMaiorQueAsAulasEncolheETodosOsTopicosAparecem() {
        val r = distribuir(listOf(6, 12, 10, 6, 12, 8, 6), aulas(20)) // 60 h de plano em 40 h de aula
        assertEquals((0..6).toSet(), r.values.flatten().toSet())
        assertTrue(r.values.all { it.isNotEmpty() })
    }

    @Test fun semHorasDivideIgual() {
        val r = distribuir(listOf(null, null), aulas(4))
        assertEquals(listOf(listOf(0), listOf(0), listOf(1), listOf(1)), r.values.toList())
    }

    @Test fun doisHorariosNoMesmoDiaSomam() {
        val r = distribuir(listOf(2, 2), listOf(d0 to 2, d0 to 2))
        assertEquals(mapOf(d0 to listOf(0, 1)), r)
    }

    @Test fun vazio() = assertEquals(emptyMap<LocalDate, List<Int>>(), distribuir(emptyList(), aulas(2)))

    private fun distribuir(h: List<Int?>, a: List<Pair<LocalDate, Int>>) = TemasDasAulas.distribuir(h, a)
}
