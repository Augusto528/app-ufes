package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class MetaDesempenhoTest {
    private fun bd(s: String) = BigDecimal(s)

    @Test fun mediaParaMeta() {
        // 20 créditos com 8,0 → meta 8,5 com mais 20 créditos exige 9,0.
        val t = listOf(MotorCR.Tentativa(bd("8.0"), 20))
        assertEquals(bd("9.00"), MotorCR.mediaParaMeta(t, bd("8.5"), 20))
        // 7,9 · 30 + x · 22 = 8,1 · 52 → x = 8,3727… → arredonda para cima 8,38
        assertEquals(bd("8.38"), MotorCR.mediaParaMeta(listOf(MotorCR.Tentativa(bd("7.9"), 30)), bd("8.1"), 22))
        assertEquals(null, MotorCR.mediaParaMeta(t, bd("8.5"), 0))
    }

    @Test fun aproveitamentoPorTipoIgnoraPesoEUsaSoCorrigidas() {
        val r = Desempenho.porTipo(listOf(
            Desempenho.Nota(TipoAvaliacao.PROVA, bd("7"), bd("10")),
            Desempenho.Nota(TipoAvaliacao.PROVA, bd("4"), bd("5")),
            Desempenho.Nota(TipoAvaliacao.TRABALHO, bd("2"), bd("2")),
        ))
        assertEquals(TipoAvaliacao.TRABALHO, r[0].tipo)
        assertEquals(bd("100.0"), r[0].percentual)
        assertEquals(bd("73.3"), r[1].percentual) // 11/15
        assertEquals(2, r[1].quantidade)
    }
}
