package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogoCursoTest {
    @Test fun contagemBateComAsPlanilhas() {
        assertEquals(56, CatalogoCurso.itens.count { !it.optativa })
        assertEquals(49, CatalogoCurso.itens.count { it.optativa })
        // Créditos obrigatórios somados da aba Prioridade por período da planilha Controle.
        assertEquals(195, CatalogoCurso.itens.filter { !it.optativa }.sumOf { it.creditos })
    }

    @Test fun achaPorCodigoOuPorNomeSemAcento() {
        assertEquals(true, CatalogoCurso.buscar("ele15971", null)?.optativa)
        val calc = CatalogoCurso.buscar(null, "CALCULO I")!!
        assertEquals(6, calc.creditos); assertEquals(90, calc.cargaHoraria); assertEquals(false, calc.optativa)
        assertEquals(true, CatalogoCurso.buscar("", "Visão Computacional")?.optativa)
        assertNull(CatalogoCurso.buscar(null, "Matéria que não existe"))
    }

    @Test fun linhasDeFormacaoBatemComOResumoDaPlanilha() {
        val contagem = CatalogoCurso.LINHAS.keys.associateWith { s -> CatalogoCurso.itens.count { s in it.siglasLinhas } }
        assertEquals(mapOf("C" to 14, "CA" to 16, "E" to 9, "SE" to 14, "T" to 8, "AD" to 11), contagem)
    }

    @Test fun preRequisitosLiberamOuTravam() {
        val ed = CatalogoCurso.buscar("INF15974", null)!! // Estruturas de Dados: POO
        assertEquals(listOf("Programação Orientada a Objetos"), ed.preRequisitos)
        assertEquals(CatalogoCurso.Acesso.TRAVADO to listOf("Programação Orientada a Objetos"), CatalogoCurso.acesso(ed, emptySet(), emptySet()))
        assertEquals(CatalogoCurso.Acesso.APOS_SEMESTRE to emptyList<String>(), CatalogoCurso.acesso(ed, emptySet(), setOf("Programação Orientada a Objetos")))
        assertEquals(CatalogoCurso.Acesso.PODE to emptyList<String>(), CatalogoCurso.acesso(ed, setOf("Programação Orientada a Objetos"), emptySet()))
        // "Geração, Transmissão e Distribuição" tem vírgula no nome e não pode ser quebrada.
        assertEquals(listOf("Geração, Transmissão e Distribuição", "Instalações Elétricas Industriais"), CatalogoCurso.buscar("ELE15994", null)!!.preRequisitos)
        // Todo pré-requisito citado existe na matriz.
        CatalogoCurso.itens.flatMap { it.preRequisitos }.forEach { assertEquals(it, CatalogoCurso.buscar(null, it)?.nome) }
    }

    @Test fun progressoDoCurso() {
        val obrig = CatalogoCurso.itens.filter { !it.optativa }
        val p0 = CatalogoCurso.progresso(emptySet(), emptySet())
        assertEquals(56, p0.obrigatoriasTotal)
        assertEquals(0, p0.obrigatoriasFeitas)
        assertEquals(obrig.mapNotNull { it.periodo }.distinct().size, p0.periodosRestantes)
        val primeiro = obrig.filter { it.periodo == 1 }.map { it.nome }.toSet()
        val p1 = CatalogoCurso.progresso(primeiro, emptySet())
        assertEquals(primeiro.size, p1.obrigatoriasFeitas)
        assertEquals(p0.periodosRestantes - 1, p1.periodosRestantes)
        assertEquals(obrig.filter { it.periodo == 1 }.sumOf { it.creditos }, p1.creditosObrigatoriosFeitos)
    }

    @Test fun obrigatoriasDoPpc2022() {
        val c2 = CatalogoCurso.buscar("ELE15940", null)!!
        assertEquals("Circuitos Elétricos II", c2.nome)
        assertEquals(listOf("Circuitos Elétricos I", "Cálculo IV"), c2.preRequisitos)
        assertEquals(listOf("Eletromagnetismo I"), CatalogoCurso.buscar("FIS14461", null)!!.coRequisitos)
        assertEquals(CatalogoCurso.Acesso.TRAVADO to listOf("Cálculo IV"), CatalogoCurso.acesso(c2, setOf("Circuitos Elétricos I"), emptySet()))
        assertEquals(CatalogoCurso.Acesso.APOS_SEMESTRE, CatalogoCurso.acesso(c2, setOf("Circuitos Elétricos I"), setOf("Cálculo IV")).first)
        // Toda obrigatória tem código; todo co-requisito existe; nenhum pré-requisito é de período igual ou posterior.
        CatalogoCurso.itens.filter { !it.optativa }.forEach { o ->
            assertNotNull(o.codigo)
            o.coRequisitos.forEach { assertEquals(it, CatalogoCurso.buscar(null, it)?.nome) }
            o.preRequisitos.forEach { assertTrue(o.nome, CatalogoCurso.buscar(null, it)!!.periodo!! < o.periodo!!) }
        }
    }
}
