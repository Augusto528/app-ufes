package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test

class ProcuraVersaoTest {
    @Test fun dizSeHaVersaoNova() {
        assertEquals(ProcuraVersao.DISPONIVEL, ProcuraVersao.comparar("v1.4.0", "1.3.3-A"))
        assertEquals(ProcuraVersao.EM_DIA, ProcuraVersao.comparar("v1.3.3", "1.3.3-A"))
        assertEquals(ProcuraVersao.EM_DIA, ProcuraVersao.comparar("v1.3.2", "1.3.3"))
        assertEquals(ProcuraVersao.PREPARANDO, ProcuraVersao.comparar(null, "1.3.3"))
    }
}
