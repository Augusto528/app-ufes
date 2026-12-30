package br.ufes.appufes.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.TimeUnit

class AtualizacaoTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun release(vararg arquivos: String) = """{"tag_name":"v9.8.7","body":"Novidades","assets":[${arquivos.joinToString(",")}]}"""
    private val apk = """{"name":"ufes-v9.8.7-A.apk","browser_download_url":"https://exemplo/a.apk","digest":"sha256:aa"}"""
    private val msi = """{"name":"ufes-v9.8.7-D.msi","browser_download_url":"https://exemplo/d.msi","digest":"sha256:bb"}"""

    @Test fun escolheOInstaladorDoWindows() {
        val n = Atualizacao.ler(release(apk, msi))!!
        assertEquals("v9.8.7", n.versao)
        assertEquals("https://exemplo/d.msi", n.url)
        assertEquals("bb", n.sha256)
        assertEquals("Novidades", n.notas)
    }

    @Test fun esperaAReleaseTerOInstalador() = assertNull(Atualizacao.ler(release(apk)))

    @Test fun confereOArquivoBaixado() {
        val origem = tmp.newFile().apply { writeText("abc") }
        val url = origem.toURI().toString()
        val destino = File(tmp.root, "baixado/ufes.msi")
        Atualizacao.baixar(url, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", destino) {}
        assertEquals("abc", destino.readText())
        assertTrue(runCatching { Atualizacao.baixar(url, "00", destino) {} }.isFailure)
        assertFalse(destino.exists())
    }

    @Test fun semSha256NaoBaixa() {
        val origem = tmp.newFile().apply { writeText("abc") }
        val destino = File(tmp.root, "baixado/sem-sha.msi")
        assertTrue(runCatching { Atualizacao.baixar(origem.toURI().toString(), null, destino) {} }.isFailure)
        assertFalse(destino.exists())
    }

    /** Roda o roteiro de verdade no Windows do CI, com um instalador e um app de mentira. */
    @Test fun instalaEReabreOApp() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        val pasta = tmp.newFolder("João da Silva")
        val msi = File(pasta, "ufes nova.msi").apply { writeText("x") }
        val instalador = File(pasta, "instalador.cmd").apply { writeText("@echo %* > \"%~dp0instalou.txt\"\r\n") }
        val app = File(pasta, "app.cmd").apply { writeText("@if exist \"%~dp0instalou.txt\" echo ok > \"%~dp0abriu.txt\"\r\n") }
        val p = Atualizacao.instalarAoFechar(msi, app.absolutePath, instalador.absolutePath)
        assertTrue(p.waitFor(60, TimeUnit.SECONDS))
        val abriu = File(pasta, "abriu.txt")
        for (i in 1..100) { if (abriu.exists()) break; Thread.sleep(100) }
        val args = File(pasta, "instalou.txt").readText()
        assertTrue(args, args.startsWith("/i \"") && "ufes nova.msi\" /passive /norestart" in args)
        assertTrue("o app não reabriu depois de instalar", abriu.exists())
        assertFalse(msi.exists())
    }
}
