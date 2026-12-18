package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LembretesSemanaTest {
    private val quarta = LocalDate.of(2026, 12, 16)
    private fun av(id: Long, d: LocalDate, nota: Boolean = false) = Lembretes.Avaliacao(id, "P$id", "Cálculo", d, nota)

    @Test fun duasProvasNaSemanaAvisamUmaVez() {
        val lista = listOf(av(1, quarta.plusDays(1)), av(2, quarta.plusDays(6)), av(3, quarta.plusDays(9)))
        val a = Lembretes.semanaDeProvas(quarta, lista, emptySet())!!
        assertTrue(a.titulo.startsWith("Semana de provas: 2"))
        assertNull(Lembretes.semanaDeProvas(quarta.plusDays(1), lista, setOf(a.chave)))
    }

    @Test fun umaProvaOuComNotaNaoAvisam() {
        assertNull(Lembretes.semanaDeProvas(quarta, listOf(av(1, quarta.plusDays(1)), av(2, quarta.plusDays(2), nota = true)), emptySet()))
    }

    @Test fun resumoSoNoDomingo() {
        val domingo = LocalDate.of(2026, 12, 20)
        assertNull(Lembretes.resumoDomingo(quarta, emptyList(), 10, null, emptySet()))
        val r = Lembretes.resumoDomingo(domingo, listOf(av(1, domingo.plusDays(2))), 12, "Física" to 4, emptySet())!!
        assertEquals("Sua semana", r.titulo)
        assertTrue(r.texto.contains("12 aulas") && r.texto.contains("P1 de Cálculo") && r.texto.contains("Física: pode faltar mais 4 h"))
        assertNull(Lembretes.resumoDomingo(domingo, emptyList(), 0, null, setOf(r.chave)))
    }

    @Test fun estudoDoDia() {
        val b = AgendaEstudo.Bloco(quarta, "Cálculo", "P1", 2, quarta.plusDays(1))
        val a = Lembretes.estudoDoDia(quarta, listOf(b), emptySet())!!
        assertEquals("Estudo de hoje: 2 h", a.titulo)
        assertEquals("2 h de Cálculo (P1 amanhã)", a.texto)
    }
}
