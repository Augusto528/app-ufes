package br.ufes.appufes.desktop

import br.ufes.appufes.data.Contato
import br.ufes.appufes.data.Professor
import br.ufes.appufes.ui.telas.LinhaProfessor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Nomes e e-mails inventados. */
class ProfessoresPcTest {
    @Test fun salvarLevaOEmailSoParaAMateriaQueNaoTem() = runBlocking {
        val b = BancoFicticio.criar(LocalDate.of(2026, 12, 1))
        val (um, dois, tres) = b.disciplinas().todas().map { it.id }
        b.professores().gravarContato(Contato(um, atendimento = "terça, 14h"))
        b.professores().gravarContato(Contato(dois, emailProfessor = "outra@exemplo.br"))
        b.professores().salvar(Professor(nome = "Ana Exemplo", email = "ana@exemplo.br"), listOf(um, dois, tres))
        val contatos = b.professores().contatos().first().associateBy { it.disciplinaId }
        assertEquals(Contato(um, "ana@exemplo.br", "terça, 14h"), contatos[um])
        assertEquals("outra@exemplo.br", contatos.getValue(dois).emailProfessor)
        assertEquals("ana@exemplo.br", contatos.getValue(tres).emailProfessor)

        val p = b.professores().todos().first().single()
        b.professores().salvar(p.copy(nome = "Ana M. Exemplo"), emptyList())
        assertEquals("editar não duplica", listOf(p.id to "Ana M. Exemplo"), b.professores().todos().first().map { it.id to it.nome })
        b.close()
    }

    @Test fun pdfTrazTodosEQuebraDePagina() {
        val f = File.createTempFile("professores", ".pdf")
        val linhas = (1..60).map { LinhaProfessor("Pessoa Inventada $it", "Matemática", listOf("Cálculo I", "Cálculo II"), listOf("pessoa.inventada.com.nome.bem.comprido$it@exemplo.br"), "Sala $it 😀") }
        ProfessoresPc.gravar(linhas, f)
        PDDocument.load(f).use { d ->
            assertTrue(d.numberOfPages > 1)
            val texto = PDFTextStripper().getText(d).replace(Regex("\\s"), "")
            for (i in 1..60) { assertTrue("nome $i", "Inventada$i" in texto); assertTrue("sala $i", "Sala$i" in texto) }
        }
        f.delete()
    }
}
