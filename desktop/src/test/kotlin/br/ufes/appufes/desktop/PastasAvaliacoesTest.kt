package br.ufes.appufes.desktop

import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Categoria
import br.ufes.appufes.dominio.TipoAvaliacao
import br.ufes.appufes.ui.telas.pastasDeAvaliacoes
import br.ufes.appufes.ui.telas.resumoDaPasta
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PastasAvaliacoesTest {
    private val hoje = LocalDate.of(2026, 10, 1)
    private fun av(id: Long, nome: String, cat: Long? = null, tipo: TipoAvaliacao = TipoAvaliacao.PROVA, nota: String? = null, dia: Long? = null) =
        Avaliacao(id = id, disciplinaId = 1, nome = nome, tipo = tipo, categoriaId = cat, nota = nota?.let(::BigDecimal), data = dia?.let(hoje::plusDays))

    @Test fun agrupaPorCategoriaEORestoPorTipo() {
        val categorias = listOf(Categoria(7, 1, "P1"), Categoria(8, 1, "P2"), Categoria(9, 1, "Vazia"))
        val pastas = pastasDeAvaliacoes(
            listOf(av(1, "Teste 1", 7), av(2, "Prova P1", 7), av(3, "Prova P2", 8), av(4, "Final", tipo = TipoAvaliacao.PROVA_FINAL), av(5, "Solta", cat = 99)), categorias,
        )
        assertEquals(listOf("P1", "P2", "Prova final", "Provas"), pastas.map { it.nome })
        assertEquals(listOf("Teste 1", "Prova P1"), pastas[0].avaliacoes.map { it.nome })
        assertEquals("cada pasta tem a sua chave", 4, pastas.map { it.chave }.toSet().size)
    }

    @Test fun porTipoIgnoraAsCategorias() {
        val pastas = pastasDeAvaliacoes(listOf(av(1, "Lista 1", 7, TipoAvaliacao.LISTA), av(2, "Prova P1", 7), av(3, "Prova P2", 8)), emptyList())
        assertEquals(listOf("Listas de exercícios" to 1, "Provas" to 2), pastas.map { it.nome to it.avaliacoes.size })
    }

    @Test fun resumoContaAsSemNotaEMostraAProxima() {
        assertEquals("1 avaliação · sem data", resumoDaPasta(listOf(av(1, "P1", nota = "8")), hoje))
        assertEquals("2 avaliações", resumoDaPasta(listOf(av(1, "A", nota = "8", dia = -9), av(2, "B", nota = "7", dia = -2)), hoje))
        val pendentes = listOf(av(1, "A", nota = "8"), av(2, "B", dia = -2), av(3, "C", dia = 9), av(4, "D", dia = 3))
        assertEquals("4 avaliações · 3 sem nota · próxima em 3 dias", resumoDaPasta(pendentes, hoje))
    }
}
