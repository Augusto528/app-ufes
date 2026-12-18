package br.ufes.appufes.dominio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuscaTest {
    @Test fun semAcentoEPalavrasSoltas() {
        assertTrue(Busca.combina("calc ii", "Cálculo II"))
        assertTrue(Busca.combina("quadro circuitos", "Foto do quadro", "Circuitos Elétricos I"))
        assertFalse(Busca.combina("fisica", "Cálculo II"))
        assertFalse(Busca.combina("  ", "Cálculo"))
    }
}
