package br.ufes.appufes.dominio

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class IcsTest {
    @Test fun eventoDeDiaInteiroComEscape() {
        val s = Ics.gerar(listOf(EventosAgenda.Prova("Circuitos II", "P1", "Prova", LocalDate.of(2026, 9, 14), "Fasores, Thévenin")), Instant.EPOCH)
        assertTrue(s.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(s.contains("DTSTART;VALUE=DATE:20260914\r\nDTEND;VALUE=DATE:20260915\r\n"))
        assertTrue(s.contains("SUMMARY:P1 · Circuitos II\r\n"))
        assertTrue(s.contains("DESCRIPTION:Prova\\nFasores\\, Thévenin\r\n"))
        assertTrue(s.endsWith("END:VCALENDAR\r\n"))
    }
}
