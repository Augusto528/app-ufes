package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class LeitorOfertaTest {
    private val oferta = LeitorOferta.ler(javaClass.classLoader!!.getResource("oferta-2027-1.txt")!!.readText().lines())
    private fun d(codigo: String) = oferta.disciplinas.first { it.codigo == codigo }

    @Test fun semestreEQuantidade() {
        assertEquals("2027/1", oferta.semestre)
        assertEquals(71, oferta.disciplinas.size)
    }

    @Test fun nomeQuebradoEmDuasLinhas() {
        assertEquals("Introdução à Engenharia Elétrica", d("ELE15923").nome)
        assertEquals("Redes de Computadores e de Automação", d("ELE15971").nome)
        assertEquals("Laboratório de Química para Engenharia", d("QUI15928").nome)
    }

    @Test fun turmasHorariosEVagas() {
        val prog = d("INF15927")
        assertEquals(1, prog.periodo)
        assertEquals(60, prog.cargaHoraria)
        assertEquals(listOf("06.1", "06.2"), prog.turmas.map { it.turma })
        assertEquals("WELLINGTON GASPERACCO", prog.turmas[0].docente)
        assertEquals(listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY), prog.turmas[0].blocos.map { it.dia })
        val poo = d("INF15933")
        assertEquals("40-15", poo.turmas[0].ofertadas)
        assertEquals(25, poo.turmas[0].disponiveis)
        // Blocos colados no mesmo dia viram um só: Ter 09–11 + 11–12.
        val circ = d("ELE15934").turmas.first { it.turma == "06.1" }
        assertTrue(circ.blocos.any { it.dia == DayOfWeek.TUESDAY && it.inicio == LocalTime.of(9, 0) && it.fim == LocalTime.of(12, 0) })
    }

    @Test fun optativaSemPeriodoESemHorario() {
        assertNull(d("ELE16012").periodo)
        assertTrue(d("ELE16012").optativa)
        assertTrue(d("ELE15970").turmas.single().blocos.isEmpty())
        assertEquals(10, d("ELE15970").periodo)
    }

    @Test fun portalVariosCursos() {
        val o = LeitorOferta.ler(javaClass.classLoader!!.getResource("oferta-portal-ficticia.txt")!!.readText().lines())
        assertEquals("2030/1", o.semestre)
        assertEquals(listOf("90 - Curso Ficticio", "92 - Segundo Curso"), o.cursos)
        assertEquals(4, o.disciplinas.size)
        val intro = o.disciplinas.first { it.codigo == "ABC00001" }
        assertEquals("Introducao a Coisas", intro.nome)
        assertEquals(1, intro.periodo) // o período do primeiro curso vale; a turma do segundo entra junto
        assertEquals(listOf("01", "02"), intro.turmas.map { it.turma })
        assertEquals("30+1", intro.turmas[0].ofertadas)
        val des = o.disciplinas.first { it.codigo == "ABC00002" }
        assertEquals(90, des.cargaHoraria)
        assertEquals(listOf("01", "02.1"), des.turmas.map { it.turma })
        // 08–09 + 09–12 viram 08–12; vagas negativas somem; nome de curso quebrado não vira horário.
        assertEquals(LocalTime.of(12, 0), des.turmas[0].blocos.single().fim)
        assertEquals(0, des.turmas[1].disponiveis)
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY), des.turmas[1].blocos.map { it.dia })
        assertEquals("PROFESSOR NÃO DEFINIDO", des.turmas[1].docente)
        assertTrue(o.disciplinas.first { it.codigo == "ABC00003" }.optativa)
        // Mesmo código em dois períodos: vale o do bloco que tem turma do curso do PDF; as turmas dos dois blocos entram.
        val rep = o.disciplinas.first { it.codigo == "ABC00004" }
        assertEquals(2, rep.periodo)
        assertEquals(listOf("01", "02"), rep.turmas.map { it.turma })
    }
}
