package br.ufes.appufes.dominio

import java.math.BigDecimal
import org.junit.Test
import org.junit.Assert.assertEquals

class NotaDoHistoricoTest {
    @Test fun `nota do historico vira media e nota final`() {
        val r = MotorNotas.doHistorico(BigDecimal("8.5"), aprovada = true)
        assertEquals(BigDecimal("8.5"), r.mediaParcial)
        assertEquals(BigDecimal("8.5"), r.notaFinal)
        assertEquals(Situacao.APROVADO, r.situacao)
        assertEquals(Situacao.REPROVADO, MotorNotas.doHistorico(BigDecimal("4.0"), aprovada = false).situacao)
    }
}
