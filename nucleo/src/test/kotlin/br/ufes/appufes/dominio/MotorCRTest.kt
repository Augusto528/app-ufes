package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class MotorCRTest {
    @Test fun historicoDaPlanilhaDaOCraDeReferencia() {
        val t = HistoricoPlanilha.registros.map { MotorCR.Tentativa(BigDecimal(it.nota), CatalogoCurso.buscar(null, it.nome)!!.creditos) }
        assertEquals(62, t.sumOf { it.creditos })
        // Mesma conta da planilha Controle, com as notas fictícias
        assertEquals(BigDecimal("7.5648233546"), MotorCR.calcular(t))
    }

    @Test fun refeitaEntraAsDuasVezes() {
        val cr = MotorCR.calcular(listOf(MotorCR.Tentativa(BigDecimal("3"), 4), MotorCR.Tentativa(BigDecimal("8"), 4), MotorCR.Tentativa(BigDecimal("9"), 2)))
        assertEquals(BigDecimal("6.2000000000"), cr) // (12 + 32 + 18) / 10
    }

    @Test fun semNadaCursadoNaoTemCr() = assertNull(MotorCR.calcular(emptyList()))
}
