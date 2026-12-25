package br.ufes.appufes.dominio

import br.ufes.appufes.dominio.Professores.Citado
import br.ufes.appufes.dominio.Professores.Ficha
import br.ufes.appufes.dominio.Professores.Grupo
import br.ufes.appufes.dominio.Professores.Ordem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nomes e e-mails inventados. */
class ProfessoresTest {
    private val fichas = listOf(
        Ficha(1, "Prof. Zélia Exemplo", "", listOf("Cálculo I", "Cálculo II"), listOf("MAT15925", "MAT15931"), true),
        Ficha(2, "Ícaro Modelo", "", listOf("Circuitos Elétricos I"), listOf("ELE15934"), true),
        Ficha(3, "Bento Teste", "engenharia eletrica", listOf("Calculo I"), listOf("MAT15925"), false),
        Ficha(4, "Joana Amostra", "", emptyList(), emptyList(), false),
    )
    private fun agrupar(o: Ordem) = Professores.agrupar(fichas, o, "2026/2")

    @Test fun ordemAlfabeticaIgnoraAcentoETitulo() = assertEquals(listOf(Grupo(null, listOf(3, 2, 4, 1))), agrupar(Ordem.NOME))

    @Test fun porDepartamentoUsaOEscritoOuODoCodigoDaMateria() = assertEquals(
        listOf(Grupo("engenharia eletrica", listOf(3, 2)), Grupo("Matemática", listOf(1)), Grupo("Sem departamento", listOf(4))), agrupar(Ordem.DEPARTAMENTO),
    )

    @Test fun porMateriaRepeteQuemDaMaisDeUma() = assertEquals(
        listOf(Grupo("Calculo I", listOf(3, 1)), Grupo("Cálculo II", listOf(1)), Grupo("Circuitos Elétricos I", listOf(2)), Grupo("Sem matéria", listOf(4))), agrupar(Ordem.MATERIA),
    )

    @Test fun porSemestreSeparaOsAtuais() {
        assertEquals(listOf(Grupo("Deste semestre (2026/2)", listOf(2, 1)), Grupo("Outros professores", listOf(3, 4))), agrupar(Ordem.SEMESTRE))
        assertEquals("sem ninguém do semestre, a lista não tem título", listOf(Grupo(null, listOf(4))), Professores.agrupar(fichas.takeLast(1), Ordem.SEMESTRE, "2026/2"))
        assertEquals(emptyList<Grupo>(), Professores.agrupar(emptyList(), Ordem.NOME, null))
    }

    @Test fun nomesEEmails() {
        assertEquals("ZE", Professores.iniciais("Profa. Dra. Zélia de Exemplo"))
        assertEquals("P", Professores.iniciais("Prof"))
        assertEquals("D", Professores.iniciais("Drauzio"))
        assertEquals("Ana Exemplo", Professores.nomeDoEmail("ana.exemplo@exemplo.br"))
        assertEquals("", Professores.nomeDoEmail("ana2.exemplo@exemplo.br"))
        assertEquals("Ana de Exemplo", Professores.nomeLegivel("ANA  DE EXEMPLO"))
        assertEquals("Ana McTeste", Professores.nomeLegivel("Ana McTeste"))
        assertTrue(Professores.emailValido(" a@b.br "))
        assertFalse(Professores.emailValido("a@b"))
    }

    @Test fun sugestoesJuntamAMesmaPessoaETiramQuemJaEstaSalvo() {
        val citados = listOf(
            Citado("ANA EXEMPLO", "", "Cálculo I"), Citado("Ana Exemplo", "ana@exemplo.br", "Cálculo II"), Citado("", "ANA@exemplo.br", "CALCULO I"),
            Citado("PROFESSOR NÃO DEFINIDO", "", "Física I"), Citado("", "", "Física II"), Citado("Bento Teste", "", "Física I"), Citado("", "caio.modelo@exemplo.br", "Física I"),
        )
        val s = Professores.sugestoes(citados, emptyList(), emptyList())
        assertEquals(listOf("Ana Exemplo", "Bento Teste", "Caio Modelo"), s.map { it.rotulo })
        assertEquals("ana@exemplo.br" to listOf("Cálculo I", "Cálculo II"), s[0].email to s[0].materias)
        assertEquals(listOf("Ana Exemplo"), Professores.sugestoes(citados, listOf("bento teste"), listOf("Caio.Modelo@exemplo.br")).map { it.rotulo })
    }
}
