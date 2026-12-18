package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DatasTest {
    private val d = LocalDate.of(2026, 9, 14)

    @Test fun formatosAceitos() {
        listOf("14/09/2026", "14/9/2026", " 14-09-26 ", "14.09.2026", "14092026", "140926", "14 9 2026").forEach { assertEquals(it, d, Datas.ler(it)) }
    }

    @Test fun invalidas() {
        listOf("", "31/02/2026", "14/09", "1409", "abc", "14/13/2026").forEach { assertNull(it, Datas.ler(it)) }
    }
}
