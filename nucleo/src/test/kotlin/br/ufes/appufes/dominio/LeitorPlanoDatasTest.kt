package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LeitorPlanoDatasTest {
    private val hoje = LocalDate.of(2026, 8, 1)

    @Test fun cronogramaComDatas() {
        val texto = """
            Data de Aprovação (Art. nº 91): 18/08/2026
            Cronograma:
            02/09 - TE1 (cap. 1 e 2)
            P1: 23/09/2026
            Semana 10 - Prova 2 (P2) 04/11
            P2 substitutiva 11/11 e 18/11
        """.trimIndent()
        val d = LeitorPlano.datas(texto, listOf("TE1", "P1", "P2", "TE2"), hoje)
        assertEquals(LocalDate.of(2026, 9, 2), d["TE1"])
        assertEquals(LocalDate.of(2026, 9, 23), d["P1"])
        assertEquals(LocalDate.of(2026, 11, 4), d["P2"])
        assertEquals(null, d["TE2"])
    }

    @Test fun p1NaoCasaComP10NemDataDeAprovacao() {
        val d = LeitorPlano.datas("Data de Aprovação: 18/08/2026 P1\nP10 em 05/10", listOf("P1"), hoje)
        assertEquals(emptyMap<String, LocalDate>(), d)
    }

    @Test fun semAnoDepoisDasFeriasVaiProProximoAno() {
        val d = LeitorPlano.datas("P1 12/03", listOf("P1"), LocalDate.of(2026, 12, 17))
        assertEquals(LocalDate.of(2027, 3, 12), d["P1"])
    }

    @Test fun planoRealSemCronogramaNaoInventaData() {
        val r = LeitorPlano.ler(javaClass.getResource("/plano-ensino-algoritmos-numericos.txt")!!.readText(), hoje)
        assertEquals(emptyMap<String, LocalDate>(), r.datas)
    }
}
