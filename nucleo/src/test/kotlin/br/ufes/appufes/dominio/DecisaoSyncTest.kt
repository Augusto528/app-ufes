package br.ufes.appufes.dominio

import br.ufes.appufes.dominio.DecisaoSync.Acao
import br.ufes.appufes.dominio.DecisaoSync.decidir
import org.junit.Assert.assertEquals
import org.junit.Test

class DecisaoSyncTest {
    @Test fun casos() {
        assertEquals("primeiro aparelho: envia", Acao.ENVIAR, decidir(null, null, false))
        assertEquals("nada mudou", Acao.NADA, decidir("5", "5", false))
        assertEquals("mudou só aqui", Acao.ENVIAR, decidir("5", "5", true))
        assertEquals("mudou só no outro", Acao.BAIXAR, decidir("7", "5", false))
        assertEquals("mudou nos dois", Acao.CONFLITO, decidir("7", "5", true))
        assertEquals("segundo aparelho com dados próprios", Acao.CONFLITO, decidir("7", null, true))
        assertEquals("segundo aparelho vazio", Acao.BAIXAR, decidir("7", null, false))
        assertEquals("conflito: Drive mais novo vence", true, DecisaoSync.driveVence(2_000, 1_000))
        assertEquals("conflito: mudança daqui mais nova vence", false, DecisaoSync.driveVence(1_000, 2_000))
    }
}
