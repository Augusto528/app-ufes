package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class EventosAgendaTest {
    private val sp = ZoneId.of("America/Sao_Paulo")

    @Test fun aulaSemanalSemOsFeriados() {
        // Segundas 10–12 de 10/08 a 14/12/2026; feriado em 07/09 (segunda) e um recesso de terça que não pega segunda.
        val e = EventosAgenda.aula(
            EventosAgenda.Aula("Cálculo III", DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0), "CT-7 sala 3", LocalDate.of(2026, 8, 10), LocalDate.of(2026, 12, 14)),
            listOf(LocalDate.of(2026, 9, 7) to LocalDate.of(2026, 9, 7), LocalDate.of(2026, 10, 13) to LocalDate.of(2026, 10, 13)),
            sp,
        )!!
        assertEquals(LocalDate.of(2026, 8, 10).atTime(10, 0).atZone(sp).toInstant().toEpochMilli(), e.inicioMs)
        assertEquals("P7200S", e.duracao)
        assertEquals("FREQ=WEEKLY;UNTIL=20261215T025959Z", e.regra)
        assertEquals("20260907T130000Z", e.excecoes) // 10h em São Paulo = 13h UTC
        assertEquals("CT-7 sala 3", e.local)
    }

    @Test fun aulaQueNaoCaiNaVigencia() {
        assertNull(EventosAgenda.aula(
            EventosAgenda.Aula("X", DayOfWeek.SUNDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), "", LocalDate.of(2026, 8, 10), LocalDate.of(2026, 8, 12)), emptyList(), sp,
        ))
    }

    @Test fun provaDiaInteiroComAvisos() {
        val e = EventosAgenda.prova(EventosAgenda.Prova("Circuitos I", "P1", "Prova", LocalDate.of(2026, 9, 20), "Leis de Kirchhoff"), sp)
        assertEquals("P1 · Circuitos I", e.titulo)
        assertEquals(true, e.diaInteiro)
        assertEquals(24 * 60 * 60 * 1000L, e.fimMs!! - e.inicioMs)
        // Início 20/09 00:00 UTC = 19/09 21:00 em SP. Aviso 1 dia antes às 9h (19/09 9h SP) = 12h antes; 3 dias antes = 2 dias + 12h.
        assertEquals(listOf(60L * 60, 12L * 60), e.avisos)
        assertEquals("Prova\nLeis de Kirchhoff\n#app-ufes", e.descricao)
    }

    @Test fun dataDoCalendarioAcademicoDeVariosDias() {
        val ev = CalendarioUfes.eventos.first { it.fim > it.inicio }
        val e = EventosAgenda.academico(ev)
        assertEquals(true, e.diaInteiro)
        assertEquals(java.time.Duration.ofDays(java.time.temporal.ChronoUnit.DAYS.between(ev.inicio, ev.fim) + 1).toMillis(), e.fimMs!! - e.inicioMs)
    }
}
