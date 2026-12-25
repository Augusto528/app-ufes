package br.ufes.appufes.desktop

import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.ui.telas.OrdemMaterias
import br.ufes.appufes.ui.telas.ordenarMaterias
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Ordem dos cards da tela inicial, com matérias e notas inventadas. */
class OrdemMateriasTest {
    private val hoje = LocalDate.of(2026, 10, 14)
    private val materias = listOf(
        Disciplina(id = 1, semestreId = 1, nome = "Circuitos", optativa = true),
        Disciplina(id = 2, semestreId = 1, nome = "Álgebra"),
        Disciplina(id = 3, semestreId = 1, nome = "Dinâmica"),
        Disciplina(id = 4, semestreId = 1, nome = "Balística", situacao = SituacaoDisciplina.APROVADO),
    )
    private fun av(materia: Long, dias: Long, nota: String? = null) = Avaliacao(
        disciplinaId = materia, nome = "P", data = hoje.plusDays(dias), nota = nota?.let(::BigDecimal), status = if (nota == null) StatusAvaliacao.PENDENTE else StatusAvaliacao.CORRIGIDA,
    )
    private val avaliacoes = listOf(av(1, -9, "6"), av(1, 3), av(2, -9, "10"), av(2, -1), av(2, 12), av(4, -9, "8.5"), av(4, 1))

    private fun ordem(o: OrdemMaterias, crescente: Boolean = false): List<Long> {
        val resultados = materias.associate { d -> d.id to MotorNotas.calcular(avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra) }
        return ordenarMaterias(materias, o, crescente, resultados, avaliacoes, hoje).map { it.id }
    }

    @Test fun padraoPoeAsOptativasNoFim() = assertEquals(listOf(2L, 3L, 4L, 1L), ordem(OrdemMaterias.PADRAO))
    @Test fun alfabeticaIgnoraOAcento() = assertEquals(listOf(2L, 4L, 1L, 3L), ordem(OrdemMaterias.ALFABETICA))
    @Test fun notaNosDoisSentidosComSemNotaNoFim() {
        assertEquals(listOf(2L, 4L, 1L, 3L), ordem(OrdemMaterias.NOTA))
        assertEquals(listOf(1L, 4L, 2L, 3L), ordem(OrdemMaterias.NOTA, crescente = true))
    }
    /** Avaliação que já passou não conta, nem a de matéria já encerrada. */
    @Test fun urgentePelaProximaAvaliacao() = assertEquals(listOf(1L, 2L, 4L, 3L), ordem(OrdemMaterias.URGENTE))
    @Test fun ordemSalvaDesconhecidaVoltaAoPadrao() = assertEquals(OrdemMaterias.PADRAO, OrdemMaterias.de("OUTRA"))
}
