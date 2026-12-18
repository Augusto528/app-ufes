package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AulaDoAnexoTest {
    private val hoje = LocalDate.of(2026, 12, 17)

    @Test fun aulaDeHojeVence() = assertEquals(hoje, AulaDoAnexo.sugerida(hoje, listOf(hoje.minusDays(2), hoje, hoje.plusDays(5))))

    @Test fun semAulaHojePegaAUltimaQuePassou() =
        assertEquals(hoje.minusDays(2), AulaDoAnexo.sugerida(hoje, listOf(hoje.minusDays(9), hoje.minusDays(2), hoje.plusDays(1))))

    @Test fun semAulaPassadaNaoSugere() = assertNull(AulaDoAnexo.sugerida(hoje, listOf(hoje.plusDays(1))))

    @Test fun opcoesIncluemAEscolhidaAntiga() {
        val datas = (0L..20L).map { hoje.minusDays(it) }
        val o = AulaDoAnexo.opcoes(hoje, datas, hoje.minusDays(30), n = 3)
        assertEquals(listOf(hoje, hoje.minusDays(1), hoje.minusDays(2), hoje.minusDays(30)), o)
    }
}
