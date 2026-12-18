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

    @Test fun recusaArquivoQueNaoEBackup() = runBlocking {
        val lixo = File.createTempFile("lixo", ".db").apply { writeText("não sou um banco") }
        val atual = Dados.abrir(File.createTempFile("atual", ".db").apply { delete() })
        assertTrue(runCatching { Dados.importar(atual, lixo) }.isFailure)
    }
}
