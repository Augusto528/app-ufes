package br.ufes.appufes.dominio

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisosPrazosTest {
    @Test fun trancamentoAbertoAvisa() {
        val a = AvisosPrazos.prazos(LocalDate.of(2027, 3, 10))
        assertTrue(a.any { it.texto.contains("Trancamento de curso") && it.texto.contains("25/03") })
    }
    @Test fun ultimoDiaEAvisoDeFim() {
        val a = AvisosPrazos.prazos(LocalDate.of(2027, 3, 25))
        assertTrue(a.any { it.texto.startsWith("Último dia: Trancamento") })
    }
    @Test fun foraDaJanelaNaoAvisa() = assertTrue(AvisosPrazos.prazos(LocalDate.of(2027, 5, 20)).isEmpty())
    @Test fun driveParado() {
        val dia = 86_400_000L
        assertEquals(4, AvisosPrazos.driveParado(true, 0, 4 * dia + 5))
        assertNull(AvisosPrazos.driveParado(true, 0, 2 * dia))
        assertNull(AvisosPrazos.driveParado(false, 0, 10 * dia))
        assertNull(AvisosPrazos.driveParado(true, null, 10 * dia))
    }
}
