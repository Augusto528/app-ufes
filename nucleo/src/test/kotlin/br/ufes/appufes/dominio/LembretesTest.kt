package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LembretesTest {
    private val hoje = LocalDate.of(2026, 9, 17)
    private fun av(id: Long, dia: Int, nota: Boolean = false) = Lembretes.Avaliacao(id, "P$id", "Cálculo", LocalDate.of(2026, 9, dia), nota)

    @Test fun tresDiasEUmDiaAntes() {
        val r = Lembretes.devidos(hoje, listOf(av(1, 20), av(2, 18), av(3, 25), av(4, 16), av(5, 20, nota = true)), emptySet())
        assertEquals(listOf("1-2026-09-20-3", "2-2026-09-18-1"), r.map { it.chave })
        assertEquals("P1 de Cálculo em 3 dias", r[0].titulo)
        assertEquals("P2 de Cálculo amanhã", r[1].titulo)
    }

    @Test fun naoRepeteEAtrasoMandaUmaVez() {
        // Celular ficou desligado: faltam 2 dias, o aviso de 3 dias ainda vai, uma vez só.
        val r = Lembretes.devidos(hoje, listOf(av(1, 19)), emptySet())
        assertEquals(listOf("1-2026-09-19-3"), r.map { it.chave })
        assertEquals(emptyList<String>(), Lembretes.devidos(hoje, listOf(av(1, 19)), setOf("1-2026-09-19-3")).map { it.chave })
    }

    @Test fun mudarAData_avisaDeNovo() {
        assertEquals(1, Lembretes.devidos(hoje, listOf(av(1, 18)), setOf("1-2026-09-20-1")).size)
    }
}
