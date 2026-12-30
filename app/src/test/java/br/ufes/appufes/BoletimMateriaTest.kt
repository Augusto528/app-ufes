package br.ufes.appufes

import br.ufes.appufes.ui.telas.FolhaPdf
import br.ufes.appufes.ui.telas.LinhaBoletim
import br.ufes.appufes.ui.telas.desenharBoletimMateria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoletimMateriaTest {
    private class Folha : FolhaPdf {
        var paginas = 0; val textos = mutableListOf<String>()
        override fun novaPagina() { paginas++ }
        override fun texto(t: String, x: Float, y: Float, negrito: Boolean, tamanho: Float) { textos += t }
        override fun largura(t: String, negrito: Boolean, tamanho: Float) = t.length * 5f
        override fun risco(y: Float) {}
    }

    @Test fun desenhaTituloResumoELinhas() {
        val f = Folha()
        desenharBoletimMateria(f, "Cálculo Fictício", "2026/2", listOf("Créditos: 4"), listOf(LinhaBoletim("Prova 1", "10/10", "1", "7 / 10")), "30/12/2026")
        assertEquals(1, f.paginas)
        assertTrue("Cálculo Fictício" in f.textos && "Prova 1" in f.textos && "7 / 10" in f.textos)
    }

    @Test fun muitasAvaliacoesPassamParaOutraPagina() {
        val f = Folha()
        desenharBoletimMateria(f, "X", "2026/2", emptyList(), List(80) { LinhaBoletim("A$it", "", "1", "sem nota") }, "30/12/2026")
        assertTrue(f.paginas >= 2)
    }
}
