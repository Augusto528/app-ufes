package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanoFormaturaTest {
    private val obrig = CatalogoCurso.itens.filter { !it.optativa }

    @Test fun doZeroRespeitaPreRequisitosECabeEmAteQuinzeSemestres() {
        val r = PlanoFormatura.simular(emptySet(), emptySet(), "2025/2", maxHoras = 450)
        assertTrue(r.semLugar.isEmpty())
        assertEquals("2026/1", r.semestres.first().nome)
        val feitas = mutableSetOf<String>()
        r.semestres.forEach { s ->
            assertTrue("${s.nome} passou do limite", s.horas <= 450)
            s.obrigatorias.forEach { m -> assertTrue("${m.nome} sem pré-requisito em ${s.nome}", m.preRequisitos.all { it in feitas }) }
            feitas += s.obrigatorias.map { it.nome }
        }
        assertEquals(obrig.size, r.semestres.sumOf { it.obrigatorias.size })
        assertEquals(PlanoFormatura.HORAS_OPTATIVAS, r.semestres.sumOf { it.horasOptativas })
        assertEquals(r.semestres.last().nome, r.formatura)
    }

    @Test fun quaseNoFimFormaNoSemestreSeguinte() {
        val faltam = setOf("Trabalho de Conclusão de Curso II", "Aspectos Legais e Éticos da Engenharia")
        val optativas = CatalogoCurso.itens.filter { it.optativa }.take(4).map { it.nome }
        val r = PlanoFormatura.simular(obrig.map { it.nome }.toSet() - faltam + optativas, emptySet(), "2030/1")
        assertEquals(listOf("2030/2"), r.semestres.map { it.nome })
        assertEquals("2030/2", r.formatura)
        assertEquals(0, r.semestres.single().horasOptativas)
    }

    @Test fun cursandoContaComoFeitaEOptativasFaltam() {
        val r = PlanoFormatura.simular(obrig.map { it.nome }.toSet() - "Trabalho de Conclusão de Curso II", setOf("Trabalho de Conclusão de Curso II"), "2026/2")
        assertEquals(listOf("2027/1"), r.semestres.map { it.nome })
        assertEquals(240, r.semestres.single().horasOptativas)
    }

    @Test fun proximoSemestre() {
        assertEquals("2027/1", PlanoFormatura.proximo("2026/2", 0))
        assertEquals("2026/2", PlanoFormatura.proximo("2026/1", 0))
        assertEquals("+3", PlanoFormatura.proximo(null, 2))
    }
}
