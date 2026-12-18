package br.ufes.appufes.dominio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersaoTest {
    @Test fun comparaNumeros() {
        assertTrue(Versao.maisNova("v1.0.1", "v1.0.0"))
        assertTrue(Versao.maisNova("v1.10.0", "v1.9.3"))
        assertTrue(Versao.maisNova("v1.0.0", "v0.1.0-beta27"))
        assertFalse(Versao.maisNova("v1.0.0", "v1.0.0"))
        assertFalse(Versao.maisNova("v1.0.0", "v1.0.1"))
        assertFalse(Versao.maisNova("v1.0", "v1.0.0"))
        // "-A" (Android) e "-D" (PC) não contam na comparação.
        assertFalse(Versao.maisNova("v1.1.2-A", "v1.1.2-A"))
        assertTrue(Versao.maisNova("v1.1.2-A", "v1.1.1-A"))
        assertFalse(Versao.maisNova("v1.1.1", "v1.1.1-A"))
    }
}
