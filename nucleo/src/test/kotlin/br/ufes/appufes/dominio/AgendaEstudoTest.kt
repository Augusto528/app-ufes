package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class AgendaEstudoTest {
    private val hoje = LocalDate.of(2026, 12, 14) // segunda

    @Test fun espalhaAsHorasAntesDaProvaSemPassarDoLimite() {
        val p1 = AgendaEstudo.Alvo("Cálculo", "P1", TipoAvaliacao.PROVA, hoje.plusDays(5), 0.5)
        val plano = AgendaEstudo.montar(hoje, listOf(p1), horasPorDia = 2)
        assertEquals(AgendaEstudo.horasNecessarias(p1), plano.blocos.sumOf { it.horas }) // 6 × 1,25 = 8
        assertEquals(8, AgendaEstudo.horasNecessarias(p1))
        assertTrue(plano.blocos.all { it.dia.isBefore(p1.data) && !it.dia.isBefore(hoje) && it.horas <= 2 })
        assertTrue(plano.semEspaco.isEmpty())
    }

    @Test fun duasProvasDividemOsDiasEOQueSobraAparece() {
        val a = AgendaEstudo.Alvo("Cálculo", "P1", TipoAvaliacao.PROVA, hoje.plusDays(2), 1.0)
        val b = AgendaEstudo.Alvo("Física", "P2", TipoAvaliacao.PROVA, hoje.plusDays(2), 1.0)
        val plano = AgendaEstudo.montar(hoje, listOf(a, b), horasPorDia = 3)
        // Só 2 dias × 3 h = 6 h para 2 × 11 h.
        assertEquals(6, plano.blocos.sumOf { it.horas })
        plano.blocos.groupBy { it.dia }.values.forEach { assertTrue(it.sumOf { b -> b.horas } <= 3) }
        assertEquals(16, plano.semEspaco.values.sum())
    }

    @Test fun ignoraPassadasEDistantes() {
        val velha = AgendaEstudo.Alvo("A", "P1", TipoAvaliacao.PROVA, hoje.minusDays(1), 0.5)
        val longe = AgendaEstudo.Alvo("B", "P1", TipoAvaliacao.PROVA, hoje.plusDays(30), 0.5)
        assertTrue(AgendaEstudo.montar(hoje, listOf(velha, longe)).blocos.isEmpty())
    }

    @Test fun avaliacaoHojeGanhaRevisaoHoje() {
        val t = AgendaEstudo.Alvo("A", "Lista", TipoAvaliacao.LISTA, hoje, 0.2)
        val plano = AgendaEstudo.montar(hoje, listOf(t), horasPorDia = 1)
        assertEquals(listOf(hoje), plano.blocos.map { it.dia })
    }

    @Test fun dificuldadePelaNotaNecessaria() {
        assertEquals(0.6, AgendaEstudo.dificuldade(null), 1e-9)
        assertEquals(0.2, AgendaEstudo.dificuldade(BigDecimal("1")), 1e-9)
        assertEquals(1.0, AgendaEstudo.dificuldade(BigDecimal("12")), 1e-9)
    }
}
