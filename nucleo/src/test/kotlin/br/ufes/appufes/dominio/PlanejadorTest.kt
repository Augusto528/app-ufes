package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class PlanejadorTest {
    @Test fun leEscreveHorarios() {
        val b = Planejador.ler("Seg 8-10; QUA 08:00-10:00, sex 13:30 às 15:10")!!
        assertEquals(Planejador.Bloco(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0)), b[0])
        assertEquals(Planejador.Bloco(DayOfWeek.FRIDAY, LocalTime.of(13, 30), LocalTime.of(15, 10)), b[2])
        assertEquals("SEG 08:00-10:00; QUA 08:00-10:00; SEX 13:30-15:10", Planejador.escrever(b))
        assertNull(Planejador.ler("segunda de manhã"))
        assertNull(Planejador.ler("SEG 10-8"))
    }

    @Test fun conflitos() {
        val m = mapOf(
            "A" to Planejador.ler("SEG 8-10")!!,
            "B" to Planejador.ler("SEG 9-11")!!,
            "C" to Planejador.ler("SEG 10-12")!!, // encosta em A, conflita com B
            "D" to Planejador.ler("TER 8-10")!!,
        )
        assertEquals(listOf("A" to "B", "B" to "C"), Planejador.conflitos(m))
    }
}
