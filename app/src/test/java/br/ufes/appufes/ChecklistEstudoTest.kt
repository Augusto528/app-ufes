package br.ufes.appufes

import br.ufes.appufes.data.PlanoEnsino
import org.junit.Assert.assertEquals
import org.junit.Test

class ChecklistEstudoTest {
    @Test fun marcaEDesmarcaTopicos() {
        val p = PlanoEnsino(disciplinaId = 1, topicos = "1. A\t6\n2. B\t\n3. C\t10")
        val um = p.alternarRevisado(2).alternarRevisado(0)
        assertEquals("0,2", um.topicosRevisados)
        assertEquals(setOf(0, 2), um.revisados)
        assertEquals("2", um.alternarRevisado(0).topicosRevisados)
        assertEquals(listOf("1. A" to 6, "2. B" to null, "3. C" to 10), p.listaTopicos)
    }
}
