package br.ufes.appufes.desktop

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BancoPcTest {
    @Test fun gravaELeNoMesmoEsquemaDoCelular() = runBlocking {
        val f = File.createTempFile("ufes", ".db").apply { delete() }
        val b = Dados.abrir(f)
        val id = b.semestres().criar("2026/2")
        assertEquals("2026/2", b.semestres().atual().first()?.nome)
        assertEquals(id, b.semestres().porNome("2026/2")?.id)
        b.close()
        // Reabre o arquivo: o Room confere a identidade do esquema.
        val de = Dados.abrir(f)
        assertEquals(1, de.semestres().quantidadeAtuais())
        de.close()
    }

    private fun pasta() = java.nio.file.Files.createTempDirectory("ufes").toFile()
    private val prefs get() = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/teste-${System.nanoTime()}")

    @Test fun recusaArquivoQueNaoEBackupEMantemOBancoAtualAberto() = runBlocking {
        val dir = pasta(); val p = prefs
        val lixo = File(dir, "lixo.db").apply { writeText("não sou um banco") }
        val atual = Dados.abrir(File(dir, "app-ufes.db"))
        atual.semestres().criar("2026/2")
        assertTrue(runCatching { Dados.importar(atual, lixo, dir, p) }.isFailure)
        // O banco em uso não pode ter sido fechado pela tentativa que falhou (foi o que apagava os dados na tela).
        assertEquals(1, atual.semestres().quantidadeAtuais())
        assertEquals("app-ufes.db", p.get("arquivo", "app-ufes.db"))
        atual.close()
    }

    @Test fun importaTrocandoDeArquivoSemSobrescreverOBancoAberto() = runBlocking {
        val dir = pasta(); val p = prefs
        val backupDb = Dados.abrir(File(dir, "backup.db")).also { it.semestres().criar("2027/1"); it.close() }
        val atual = Dados.abrir(File(dir, "app-ufes.db"))
        atual.semestres().criar("2026/2")
        val novo = Dados.importar(atual, File(dir, "backup.db"), dir, p)
        assertEquals("2027/1", novo.semestres().atual().first()?.nome)
        assertTrue(File(dir, "antes-da-importacao.db").exists())
        assertTrue(p.get("arquivo", "") .startsWith("app-ufes-"))
        // E dá para gravar no banco novo (criar semestre voltou a funcionar).
        novo.semestres().criar("2027/2")
        assertEquals(2, novo.semestres().todos().first().size)
        novo.close()
    }
}
