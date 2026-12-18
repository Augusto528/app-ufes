package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class LeitorEmailNotasTest {
    private val materias = listOf(
        LeitorEmailNotas.Materia(1, "Cálculo III", "MAT15936", listOf(LeitorEmailNotas.Pendente(11, "Prova 1"), LeitorEmailNotas.Pendente(12, "Prova 2"))),
        LeitorEmailNotas.Materia(2, "Física II", "", listOf(LeitorEmailNotas.Pendente(21, "Lista 3"))),
    )
    private fun email(assunto: String, corpo: String) = LeitorEmailNotas.Email("x", "prof@ufes.br", assunto, corpo)

    @Test fun listaPorMatricula() {
        val s = LeitorEmailNotas.analisar(
            email("Notas da P2 - Calculo III", "Seguem as notas:\n2025100001  7,5\n2025109999 8,25\n2025100002 3,0"),
            materias, "2025109999", "",
        )!!
        assertEquals(1L, s.materiaId); assertEquals(12L, s.avaliacaoId); assertEquals(BigDecimal("8.25"), s.nota); assertEquals(true, s.identificado)
    }

    @Test fun mensagemDiretaComUnicaPendente() {
        val s = LeitorEmailNotas.analisar(email("Física II", "Olá, sua nota na lista foi 9.\nAtt."), materias, "2025109999", "")!!
        assertEquals(21L, s.avaliacaoId); assertEquals(BigDecimal("9"), s.nota); assertEquals(false, s.identificado)
    }

    @Test fun ignoraEmailSemMateria() {
        assertNull(LeitorEmailNotas.analisar(email("Reunião", "nota: amanhã às 10"), materias, "2025109999", ""))
    }

    @Test fun naoPegaPedacoDaMatriculaNemPorcentagem() {
        val s = LeitorEmailNotas.analisar(email("MAT15936", "Aluno 2025.109.999 - presença 80% - nota 6,5"), materias, "2025109999", "")!!
        assertEquals(BigDecimal("6.5"), s.nota)
        assertNull("duas pendentes e nenhuma citada", s.avaliacaoId)
    }
}

class LeitorEmailSalaDeAulaTest {
    private val materias = listOf(LeitorEmailNotas.Materia(3, "Visão Computacional", "", listOf(LeitorEmailNotas.Pendente(31, "Trabalho final"))))

    @Test fun salaDeAulaLeFracaoENaoAHora() {
        val e = LeitorEmailNotas.Email("1", "\"Prof (Sala de Aula)\" <no-reply@classroom.google.com>", "Nota: \"Python Jupyter Notebook - Triangulation\"",
            "Prof atribuiu uma nota ao seu trabalho em 4:23 PM, dez.\nVisão Computacional\nPython Jupyter Notebook - Triangulation\n4/5")
        val s = LeitorEmailNotas.analisar(e, materias, "2025109999", "")!!
        assertEquals(java.math.BigDecimal("4"), s.nota)
        assertEquals(java.math.BigDecimal("5"), s.notaMaxima)
        assertEquals(true, s.identificado)
        assertEquals("Python Jupyter Notebook - Triangulation", s.titulo)
        assertNull(s.avaliacaoId)
    }

    @Test fun horaNaoViraNota() {
        val e = LeitorEmailNotas.Email("2", "prof@ufes.br", "Visão Computacional", "Nota da prova sai amanhã às 4:23 PM")
        assertNull(LeitorEmailNotas.analisar(e, materias, "", "")?.nota)
    }
}
