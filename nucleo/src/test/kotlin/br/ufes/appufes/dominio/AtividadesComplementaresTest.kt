package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test

class AtividadesComplementaresTest {
    private val ac = AtividadesComplementares

    @Test fun tabelaTem20TiposComEixosDoDocumento() {
        assertEquals(20, ac.tipos.size)
        assertEquals(listOf(11, 2, 4, 3), AtividadesComplementares.Eixo.entries.map { e -> ac.tipos.count { it.eixo == e } })
    }

    @Test fun eixoLimitadoA120EOTotalPrecisaDeDoisEixos() {
        // 200 h só de ensino contam 120: ainda faltam 45 h, de outro eixo.
        val r = ac.resumo(listOf("ATV03064" to 120, "ATV03062" to 80))
        assertEquals(200, r.eixos.first().registradas)
        assertEquals(120, r.contam)
        assertEquals(45, r.faltam)
        val r2 = ac.resumo(listOf("ATV03064" to 120, "ATV03061" to 75, "livre" to 10))
        assertEquals(195, r2.contam)
        assertEquals(0, r2.faltam)
        assertEquals(10, r2.semTipo)
    }
}
