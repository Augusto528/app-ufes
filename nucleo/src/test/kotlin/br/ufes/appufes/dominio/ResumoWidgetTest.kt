package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ResumoWidgetTest {
    private val agora = LocalDateTime.of(2026, 9, 15, 10, 30)

    @Test fun escolheOsProximos() {
        val l = ResumoWidget.linhas(
            agora,
            listOf(
                ResumoWidget.Aula("Cálculo", LocalDate.of(2026, 9, 15), LocalTime.of(8, 0), ""), // já passou
                ResumoWidget.Aula("Física", LocalDate.of(2026, 9, 16), LocalTime.of(10, 0), "CT-2"),
                ResumoWidget.Aula("Circuitos", LocalDate.of(2026, 9, 15), LocalTime.of(13, 0), ""),
            ),
            listOf(ResumoWidget.Prova("Física", "P1", LocalDate.of(2026, 9, 14)), ResumoWidget.Prova("Cálculo", "P2", LocalDate.of(2026, 9, 18))),
            listOf(ResumoWidget.Folga("Cálculo", 10), ResumoWidget.Folga("Física", 4)),
        )
        assertEquals(listOf("Aula: Circuitos, hoje 13:00", "Prova: P2 de Cálculo, 18/09", "Faltas: pode faltar mais 4 h em Física"), l)
    }

    @Test fun vazio() {
        assertEquals(listOf("Sem próximas aulas", "Nenhuma avaliação com data", "Faltas: sem dados"), ResumoWidget.linhas(agora, emptyList(), emptyList(), emptyList()))
    }
}

class ResumoWidgetItensTest {
    private val agora = LocalDateTime.of(2026, 9, 15, 10, 30)

    @Test fun soOsItensEscolhidosNaOrdemFixa() {
        val aulas = listOf(
            ResumoWidget.Aula("Física", LocalDate.of(2026, 9, 15), LocalTime.of(13, 0), ""),
            ResumoWidget.Aula("Cálculo", LocalDate.of(2026, 9, 15), LocalTime.of(8, 0), ""),
            ResumoWidget.Aula("Circuitos", LocalDate.of(2026, 9, 16), LocalTime.of(8, 0), ""),
        )
        val l = ResumoWidget.linhas(
            agora, aulas, emptyList(), emptyList(),
            itens = setOf(ResumoWidget.Item.NOTA_NECESSARIA, ResumoWidget.Item.CR, ResumoWidget.Item.AULAS_HOJE),
            cr = java.math.BigDecimal("7.5669354839"),
            necessarias = listOf(
                ResumoWidget.Necessaria("Cálculo", java.math.BigDecimal("9.2"), false),
                ResumoWidget.Necessaria("Física", java.math.BigDecimal("4.01"), true),
            ),
        )
        assertEquals(listOf("Hoje: Cálculo 08:00, Física 13:00", "CR: 7,56", "Nota: precisa de 4,01 na final de Física"), l)
    }

    @Test fun lerEGravar() {
        val i = setOf(ResumoWidget.Item.CR, ResumoWidget.Item.PROXIMA_AULA)
        assertEquals("PROXIMA_AULA,CR", ResumoWidget.gravar(i))
        assertEquals(i, ResumoWidget.ler("PROXIMA_AULA,CR,XYZ"))
        assertEquals(ResumoWidget.PADRAO, ResumoWidget.ler(""))
        assertEquals(ResumoWidget.PADRAO, ResumoWidget.ler(null))
    }
}
