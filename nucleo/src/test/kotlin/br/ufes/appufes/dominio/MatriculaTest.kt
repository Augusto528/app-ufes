package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test

class MatriculaTest {
    private fun d(codigo: String, nome: String) = LeitorOferta.Disciplina(codigo, nome, 4, 60, emptyList())
    private val oferta = listOf(
        d("ELE15940", "CIRCUITOS ELETRICOS II"), d("FIS14461", "FISICA IV"), d("XYZ00001", "TOPICOS NOVOS"), d("MAT15925", "CALCULO I"),
    )

    @Test fun cruzaOfertaComOQueFoiFeito() {
        val concl = setOf("Circuitos Elétricos I", "Cálculo I", "Física II")
        val cursando = setOf("Cálculo IV")
        val sem = Matricula.avaliar(oferta, concl, cursando, provaveis = setOf("Cálculo IV"), contarProvaveis = false).associateBy { it.disciplina.codigo }
        assertEquals(Matricula.Status.SE_PASSAR, sem.getValue("ELE15940").status)
        assertEquals(listOf("Cálculo IV"), sem.getValue("ELE15940").dependeDe)
        assertEquals(Matricula.Status.LIBERADA, sem.getValue("FIS14461").status)
        assertEquals(listOf("Eletromagnetismo I"), sem.getValue("FIS14461").coPendentes)
        assertEquals(Matricula.Status.SEM_REGRAS, sem.getValue("XYZ00001").status)
        assertEquals(Matricula.Status.FEITA, sem.getValue("MAT15925").status)

        val com = Matricula.avaliar(oferta, concl, cursando, provaveis = setOf("Cálculo IV"), contarProvaveis = true).associateBy { it.disciplina.codigo }
        assertEquals(Matricula.Status.LIBERADA, com.getValue("ELE15940").status)

        val nada = Matricula.avaliar(oferta, emptySet(), emptySet(), emptySet(), true).associateBy { it.disciplina.codigo }
        assertEquals(Matricula.Status.TRAVADA, nada.getValue("ELE15940").status)
        assertEquals(listOf("Circuitos Elétricos I", "Cálculo IV"), nada.getValue("ELE15940").faltam)
    }
}
