package br.ufes.appufes.desktop

import br.ufes.appufes.data.Oferta
import br.ufes.appufes.data.PlanoHistorico
import br.ufes.appufes.dominio.LeitorHistorico
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PdfTest {
    private fun banco() = Dados.abrir(File.createTempFile("pdf", ".db").apply { delete() })

    @Test fun leOfertaRealESalva() = runBlocking {
        val o = Pdf.oferta(File("../app/src/test/resources/oferta-2027-1.pdf"))
        assertEquals("2027/1", o.semestre)
        assertEquals(71, o.disciplinas.size)
        val b = banco()
        Oferta.salvar(b.ofertas(), o, null)
        assertEquals(o, b.ofertas().ultima().first()!!.oferta)
        b.close()
    }

    @Test fun aplicaHistoricoNumaTransacao() = runBlocking {
        val r = LeitorHistorico.ler(File("../nucleo/src/test/resources/historico-parcial.txt").readText())
        val b = banco()
        val plano = PlanoHistorico.planejar(b.semestres(), b.disciplinas(), r)
        assertTrue(plano.isNotEmpty())
        assertEquals(plano.count { it.acao != PlanoHistorico.Acao.IGUAL }, b.aplicarHistorico(plano))
        assertTrue(PlanoHistorico.planejar(b.semestres(), b.disciplinas(), r).all { it.acao == PlanoHistorico.Acao.IGUAL })
        b.close()
    }
}

class BandejaTest {
    @Test fun resumoSemDadosNaoQuebra() = runBlocking {
        val b = Dados.abrir(File.createTempFile("bandeja", ".db").apply { delete() })
        assertEquals(listOf("CR: sem notas", "Nenhum semestre atual"), resumoBandeja(b))
        b.close()
    }
}

class SyncPcTest {
    @Test fun assinaturaMudaSoComOsDados() = runBlocking {
        val b = Dados.abrir(File.createTempFile("sync", ".db").apply { delete() })
        val vazio = SyncPc.assinatura(b)
        assertEquals(vazio, SyncPc.assinatura(b))
        b.semestres().criar("2026/2")
        val com = SyncPc.assinatura(b)
        assertTrue(com != vazio)
        assertEquals(com, SyncPc.assinatura(b))
        b.close()
    }
}
