package br.ufes.appufes

import br.ufes.appufes.ui.telas.formatarNota
import br.ufes.appufes.ui.telas.lerNota
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FormatosTest {
    @Test fun formataComVirgula() {
        assertEquals("7,5", formatarNota(BigDecimal("7.5")))
        assertEquals("8,0", formatarNota(BigDecimal("8")))
        assertEquals("8,59", formatarNota(BigDecimal("8.589999999999998")))
    }

    @Test fun leVirgulaEPonto() {
        assertEquals(BigDecimal("6.47"), lerNota("6,47").getOrThrow())
        assertEquals(BigDecimal("6.47"), lerNota(" 6.47 ").getOrThrow())
        assertNull(lerNota("").getOrThrow())
    }

    @Test fun recusaForaDeZeroADez() {
        assertTrue(lerNota("13").isFailure)
        assertTrue(lerNota("-1").isFailure)
        assertTrue(lerNota("abc").isFailure)
    }
}
