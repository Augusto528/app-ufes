package br.ufes.appufes.desktop

import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Horario
import br.ufes.appufes.dominio.StatusAvaliacao
import java.io.File
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Um semestre inventado (matérias, notas e faltas), em volta do dia [hoje]. */
object BancoFicticio {
    suspend fun criar(hoje: LocalDate): BancoPc {
        val b = Dados.abrir(File.createTempFile("ufes", ".db").apply { delete() })
        val s = b.semestres().criar("2026/2")
        suspend fun materia(nome: String, dias: List<DayOfWeek>, hora: Int, notas: List<Triple<String, String?, Long>>): Long {
            val id = b.disciplinas().inserir(Disciplina(semestreId = s, nome = nome, creditos = 4, cargaHoraria = 60, sala = "Sala 1"))
            dias.forEach { b.frequencia().salvarHorario(Horario(disciplinaId = id, diaSemana = it, inicio = LocalTime.of(hora, 0), fim = LocalTime.of(hora + 2, 0), unidades = 2, vigenciaInicio = hoje.minusDays(60), vigenciaFim = hoje.plusDays(60))) }
            notas.forEach { (n, nota, dia) -> b.avaliacoes().inserir(Avaliacao(disciplinaId = id, nome = n, data = hoje.plusDays(dia), nota = nota?.let(::BigDecimal), status = if (nota == null) StatusAvaliacao.PENDENTE else StatusAvaliacao.CORRIGIDA)) }
            return id
        }
        val seg = DayOfWeek.MONDAY; val ter = DayOfWeek.TUESDAY; val qua = DayOfWeek.WEDNESDAY; val qui = DayOfWeek.THURSDAY; val sex = DayOfWeek.FRIDAY
        materia("Sinais e Sistemas", listOf(seg, qua), 8, listOf(Triple("P1", "8", -20), Triple("Lista 2", null, -3), Triple("P2", null, 5)))
        materia("Eletrônica Básica I", listOf(seg, qua, sex), 10, listOf(Triple("P1", "5.5", -18), Triple("P2", null, 44)))
        materia("Conversão Eletromecânica de Energia", listOf(ter, qui), 10, listOf(Triple("Teste 1", null, -2), Triple("P1", null, 8), Triple("P2", null, 50)))
        materia("Eletromagnetismo II", listOf(ter, qui), 8, listOf(Triple("P1", "9.2", -15), Triple("P2", null, 41)))
        materia("Sistemas Embarcados II", listOf(ter, qui), 14, listOf(Triple("P1", "7.5", -12), Triple("Relatório", null, -1)))
        return b
    }
}
