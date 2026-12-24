package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/** Matérias, datas e notas fictícias. */
class WidgetsTest {
    private val quarta = LocalDate.of(2026, 10, 14)
    private val a = Widgets.Materia(1, "Matéria A", "Mat. A", 1)
    private val b = Widgets.Materia(2, "Matéria B", "Mat. B", 2)
    private fun h(hora: Int, min: Int = 0) = LocalTime.of(hora, min)
    private fun aula(m: Widgets.Materia, d: LocalDate, i: Int, f: Int) = Widgets.Aula(m, d, h(i), h(f), "")
    private fun em(d: LocalDate, hora: Int, min: Int = 0) = LocalDateTime.of(d, h(hora, min))

    private val aulas = listOf(aula(b, quarta, 10, 12), aula(a, quarta, 8, 10), aula(a, quarta, 14, 16), aula(b, quarta.plusDays(1), 8, 10))

    @Test fun aulasDeHojeMostramAQuePassouAdeAgoraEQuantoFaltaParaAProxima() {
        val r = Widgets.aulasDoDia(aulas, emptyList(), em(quarta, 10, 40))
        assertEquals("Aulas de hoje" to "Quarta", r.titulo to r.dia)
        assertEquals(listOf(Widgets.EstadoLinha.PASSOU, Widgets.EstadoLinha.AGORA, Widgets.EstadoLinha.DEPOIS), r.linhas.map { it.estado })
        assertEquals(listOf(null, "1h20", "3h20"), r.linhas.map { it.falta })
    }

    @Test fun depoisDaUltimaAulaMostraOProximoDiaComAula() {
        val r = Widgets.aulasDoDia(aulas, emptyList(), em(quarta, 16))
        assertEquals("Aulas de amanhã" to "Quinta", r.titulo to r.dia)
        assertEquals(1, r.linhas.size)
        val longe = Widgets.aulasDoDia(listOf(aula(a, quarta.plusDays(9), 8, 10)), emptyList(), em(quarta, 9))
        assertEquals("Próximas aulas" to "Sexta, 23/10", longe.titulo to longe.dia)
    }

    @Test fun feriadoESemestreAcabadoViramMensagem() {
        val feriado = listOf(Widgets.Feriado("Feriado X", quarta, quarta))
        assertEquals("Hoje não tem aula: Feriado X 🎉", Widgets.aulasDoDia(aulas.filter { it.data != quarta }, feriado, em(quarta, 9)).vazio)
        // Aula extra marcada no feriado continua aparecendo.
        assertNull(Widgets.aulasDoDia(aulas, feriado, em(quarta, 9)).vazio)
        assertEquals("Nenhuma aula daqui para frente.", Widgets.aulasDoDia(emptyList(), emptyList(), em(quarta, 9)).vazio)
    }

    @Test fun proximasEmOrdemELancarSoAsQueJaAconteceram() {
        val p = listOf(
            Widgets.Prova(1, a, "P2", quarta.plusDays(5)), Widgets.Prova(2, a, "P1", quarta), Widgets.Prova(3, b, "T1", quarta.minusDays(3)),
            Widgets.Prova(4, b, "T2", quarta.minusDays(1)), Widgets.Prova(5, a, "Sem data", null),
        )
        assertEquals(listOf("P1", "P2"), Widgets.proximas(p, quarta).map { it.nome })
        val g = Widgets.aLancar(p, quarta)
        assertEquals(listOf("Matéria B" to listOf("T1", "T2"), "Matéria A" to listOf("P1")), g.map { it.materia.nome to it.provas.map { x -> x.nome } })
        assertEquals("Nenhuma nota pendente. 🎉\nPróxima: P2 · Matéria A · em 5 dias", Widgets.nadaALancar(p, quarta))
        assertEquals("Nenhuma nota pendente. 🎉", Widgets.nadaALancar(emptyList(), quarta))
    }

    @Test fun prazoFicaVermelhoAteAmanhaEAmareloAteQuatroDias() {
        assertEquals(listOf(Widgets.Tom.RUIM, Widgets.Tom.RUIM, Widgets.Tom.ATENCAO, Widgets.Tom.NEUTRO), listOf(0L, 1, 4, 5).map { Widgets.tomDoPrazo(quarta, quarta.plusDays(it)) })
        assertEquals(listOf("hoje", "amanhã", "em 2 dias"), listOf(0L, 1, 2).map { Widgets.quando(quarta, quarta.plusDays(it)) })
    }

    @Test fun faltasDaMaisApertadaParaAMaisFolgada() {
        val l = Widgets.ordenarFaltas(listOf(Widgets.Faltas(a, 4, 0, 15), Widgets.Faltas(b, 16, 0, 15), Widgets.Faltas(a, 8, 3, 15), Widgets.Faltas(a, 1, 0, 0)))
        assertEquals(listOf("16h de 15h · passou", "8h de 15h · sobram 4h", "4h de 15h · sobram 11h"), l.map { it.texto })
        assertEquals(listOf(Widgets.Tom.RUIM, Widgets.Tom.ATENCAO, Widgets.Tom.BOM), l.map { it.tom })
    }

    @Test fun crDoSemestrePesaPorCreditoEMediaNao() {
        val n = Widgets.notas(BigDecimal("7.3"), listOf(Widgets.Media(a, BigDecimal("6"), 6, false, true), Widgets.Media(b, BigDecimal("9"), 3, true, false)))
        assertEquals("7,00", Widgets.decimal(n.crSemestre, 2))
        assertEquals("7,50", Widgets.decimal(n.media, 2))
        assertTrue(n.parcial)
        assertEquals("—", Widgets.decimal(Widgets.notas(null, emptyList()).media, 2))
    }

    private fun item(id: Long, nota: String?, maxima: String = "10") = ItemAvaliacao(id, TipoAvaliacao.PROVA, BigDecimal.ONE, BigDecimal(maxima), nota?.let(::BigDecimal), if (nota == null) StatusAvaliacao.PENDENTE else StatusAvaliacao.CORRIGIDA)
    private fun passar(itens: List<ItemAvaliacao>, regra: RegraAprovacao = RegraAprovacao()) = Widgets.passar(
        a, MotorNotas.calcular(itens, regra), regra, itens.filter { it.nota == null }.map { Widgets.Pendente("P${it.id}", quarta.minusDays(it.id), it.notaMaxima) },
    )

    @Test fun passarDiretoDizOMinimoNaEscalaDeCadaAvaliacaoSempreParaCima() {
        val p = passar(listOf(item(1, "6"), item(2, null), item(3, null, "3")))
        assertEquals(Widgets.EstadoPassar.PRECISA, p.estado)
        assertEquals(75, p.porcento)
        // Mais antiga primeiro; 7,5 de 10 e 2,25 de 3 viram 7,5 e 2,3.
        assertEquals(listOf("P3 2,3/3", "P2 7,5/10"), p.minimos.map { "${it.nome} ${Widgets.decimal(it.precisa, 1)}/${it.maximaTexto}" })
        assertEquals(Widgets.Tom.ATENCAO, passar(listOf(item(1, "5"), item(2, null))).tom)
    }

    @Test fun passarDiretoNosOutrosEstados() {
        assertEquals("Garantido: mesmo zerando fica com 7,00", passar(listOf(item(1, "10"), item(2, "10"), item(3, "8"), item(4, null))).texto)
        assertEquals("Tirando tudo chega a 6,00: vai para a final (precisa de 4,0)", passar(listOf(item(1, "2"), item(2, null))).texto)
        assertEquals("Tirando tudo chega a 6,00: não alcança 7,0", passar(listOf(item(1, "2"), item(2, null)), RegraAprovacao(temProvaFinal = false)).texto)
        assertEquals("Precisa de 5,0 na prova final", passar(listOf(item(1, "5"))).texto)
        assertEquals("Passou direto com 8,0", passar(listOf(item(1, "8"))).texto)
        assertEquals("Cadastre as avaliações e os pesos", passar(emptyList()).texto)
        val ordem = Widgets.ordenarPassar(listOf(passar(listOf(item(1, "8"))), passar(emptyList()), passar(listOf(item(1, "2"), item(2, null))), passar(listOf(item(1, null)))), quarta)
        assertEquals(listOf(Widgets.EstadoPassar.PRECISA, Widgets.EstadoPassar.FINAL, Widgets.EstadoPassar.SEM_AVALIACOES, Widgets.EstadoPassar.ENCERRADA), ordem.map { it.estado })
    }

    @Test fun gradeCobreHorasInteirasESabadoSoComAula() {
        val x = Widgets.Horario(a, DayOfWeek.MONDAY, h(7, 30), h(9, 10), "")
        assertEquals(Widgets.Grade(7, 10, DayOfWeek.entries.take(5)), Widgets.grade(listOf(x)))
        assertEquals(6, Widgets.grade(listOf(x, x.copy(dia = DayOfWeek.SATURDAY)))!!.dias.size)
        assertNull(Widgets.grade(emptyList()))
        val segunda = quarta.minusDays(2)
        assertEquals("agora: Mat. A", Widgets.ladoDaGrade(listOf(x), em(segunda, 8)))
        assertEquals("próxima às 07:30", Widgets.ladoDaGrade(listOf(x), em(segunda, 7)))
        assertNull(Widgets.ladoDaGrade(listOf(x), em(segunda, 10)))
    }

    @Test fun mesComecaNoDomingoEDestacaOQueAindaNaoPassou() {
        val s = Widgets.semanas(YearMonth.of(2026, 10))
        assertEquals(5, s.size)
        assertEquals(LocalDate.of(2026, 10, 1), s[0][4])
        assertTrue(s.all { it.size == 7 })
        val dezembro = YearMonth.of(2026, 12)
        assertEquals("Dezembro de 2026", Widgets.nomeDoMes(dezembro))
        assertEquals(listOf("Recesso acadêmico", "Natal"), Widgets.destaquesDoMes(dezembro, LocalDate.of(2026, 12, 24)).map { it.nome })
        assertEquals(LocalDate.of(2026, 12, 14), Widgets.destaquesDoMes(dezembro, quarta).first().inicio)
    }

    @Test fun eventosQueSeCruzamFicamEmPistasDiferentes() {
        val p = CalendarioUfes.pistas(Widgets.eventosDoMes(YearMonth.of(2026, 12)))
        for ((e, n) in p) for ((f, m) in p) if (e !== f && n == m) assertTrue("${e.nome} x ${f.nome}", e.fim < f.inicio || f.fim < e.inicio)
    }

    @Test fun siteTemCorFixaEEnderecoCurto() {
        assertEquals("ufes.br", Widgets.hospedeiro("https://www.ufes.br/"))
        assertEquals(Widgets.corDoSite("ufes.br"), Widgets.corDoSite("ufes.br"))
        assertEquals(LinksUfes.todos.size, LinksUfes.todos.map { Widgets.hospedeiro(it.url) }.count { it.endsWith("ufes.br") })
    }
}
