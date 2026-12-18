package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarioUfesTest {
    @Test fun semestresDosDocumentos() {
        assertEquals(LocalDate.of(2026, 12, 16), CalendarioUfes.periodo("2026/2")!!.second) // Decisão Ad Referendum 10/2026
        assertEquals(LocalDate.of(2027, 3, 8) to LocalDate.of(2027, 7, 13), CalendarioUfes.periodo("2027/1"))
    }

    @Test fun avisos() {
        assertEquals(listOf("Amanhã: Provas finais de 2026/2"), CalendarioUfes.avisosDoDia(LocalDate.of(2026, 12, 16)).map { it.second })
        val ultimo = CalendarioUfes.avisosDoDia(LocalDate.of(2027, 3, 25)).map { it.second }
        assertTrue(ultimo.contains("Último dia: Trancamento de curso (Portal do Aluno) 2027/1"))
        assertTrue(CalendarioUfes.avisosDoDia(LocalDate.of(2027, 3, 24)).map { it.second }.contains("Amanhã: Ajuste de matrícula (Portal do Aluno) 2027/1"))
    }

    @Test fun feriadosNoSemestre() {
        val (i, f) = CalendarioUfes.periodo("2027/1")!!
        val nomes = CalendarioUfes.diasSemAula(i, f).map { it.nome }
        assertTrue("Tiradentes" in nomes && "Corpus Christi" in nomes)
        assertTrue("Carnaval" !in nomes) // antes do início
    }

    @Test fun proximos() {
        assertEquals("Acompanhar notas e pedir retificação (2026/2)", CalendarioUfes.proximos(LocalDate.of(2026, 12, 13)).first().nome)
    }
}
