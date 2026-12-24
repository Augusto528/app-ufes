package br.ufes.appufes.ui.telas

import br.ufes.appufes.data.AvaliacaoDao
import br.ufes.appufes.data.CategoriaDao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.FrequenciaDao
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.TipoAvaliacao
import br.ufes.appufes.dominio.Widgets
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/** Lê do banco o que os widgets mostram, igual no celular e no PC. */
class DadosWidgets(
    private val semestres: SemestreDao, private val disciplinas: DisciplinaDao, private val avaliacoes: AvaliacaoDao,
    private val categorias: CategoriaDao, private val frequencia: FrequenciaDao,
) {
    suspend fun ler(agora: LocalDateTime): Widgets.Dados {
        val hoje = agora.toLocalDate()
        val cr = MotorCR.calcular(
            disciplinas.todas().filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
                .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) },
        )
        val feriados = frequencia.listaFeriados().map { Widgets.Feriado(it.descricao, it.inicio, it.fim) }
        val semestre = semestres.atual().first() ?: return Widgets.Dados(
            null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), Widgets.notas(cr, emptyList()), feriados, emptyMap(), Widgets.FaltaDeHoje.SEM_AULA,
        )
        val materias = disciplinas.listaDoSemestre(semestre.id).filter { !it.arquivada }
        val cores = Widgets.cores(materias.map { it.id })
        val etiqueta = materias.associate { it.id to Widgets.Materia(it.id, it.nome, abreviarNome(it.nome), cores.getValue(it.id)) }
        val salas = materias.associate { it.id to it.sala }
        val horarios = frequencia.horariosDoSemestre(semestre.id).first()
        val salaDoHorario = horarios.associate { it.id to it.sala }
        val aulas = frequencia.aulasDoSemestre(semestre.id).first().filter { it.disciplinaId in etiqueta && it.estado != EstadoAula.CANCELADA }
        val notas = materias.map { d -> notasDe(d, etiqueta.getValue(d.id)) }
        return Widgets.Dados(
            semestre = semestre.nome,
            aulas = aulas.filter { it.estado != EstadoAula.NAO_ACONTECEU && it.data >= hoje }.map {
                Widgets.Aula(etiqueta.getValue(it.disciplinaId), it.data, it.inicio, it.fim, salaDoHorario[it.horarioId].orEmpty().ifBlank { salas[it.disciplinaId].orEmpty() })
            },
            horarios = horarios.map { Widgets.Horario(etiqueta.getValue(it.disciplinaId), it.diaSemana, it.inicio, it.fim, it.sala.ifBlank { salas[it.disciplinaId].orEmpty() }) },
            semNota = notas.flatMap { it.semNota },
            faltas = Widgets.ordenarFaltas(materias.map { d ->
                val r = MotorFrequencia.calcular(aulas.filter { it.disciplinaId == d.id }.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora)
                Widgets.Faltas(etiqueta.getValue(d.id), r.faltasRegistradas, r.faltasIncertas, r.limite)
            }),
            passar = Widgets.ordenarPassar(notas.map { it.passar }, hoje),
            notas = Widgets.notas(cr, notas.mapNotNull { it.media }),
            feriados = feriados,
            diasComFalta = aulas.filter { MotorFrequencia.faltaRegistrada(it.info()) }.groupBy({ it.data }) { Widgets.Falta(etiqueta.getValue(it.disciplinaId).nome, it.unidades) },
            hojeFalta = when {
                aulasDeHojeSemFalta(aulas, etiqueta.keys, hoje).isNotEmpty() -> Widgets.FaltaDeHoje.MARCAR
                aulas.any { it.data == hoje && MotorFrequencia.faltaRegistrada(it.info()) } -> Widgets.FaltaDeHoje.DESFAZER
                else -> Widgets.FaltaDeHoje.SEM_AULA
            },
        )
    }

    private class NotasDaMateria(val semNota: List<Widgets.Prova>, val passar: Widgets.Passar, val media: Widgets.Media?)

    private suspend fun notasDe(d: Disciplina, m: Widgets.Materia): NotasDaMateria {
        val lista = avaliacoes.listaDaDisciplina(d.id)
        val r = MotorNotas.calcular(lista.map { it.item() }, d.regra, config = configNotas(d, categorias.listaDaDisciplina(d.id), categorias.listaExtras(d.id)))
        val pendentes = lista.filter { !it.item().corrigida && it.tipo != TipoAvaliacao.PROVA_FINAL && it.tipo != TipoAvaliacao.SUBSTITUTIVA }
        val encerrada = if (d.situacao == SituacaoDisciplina.CURSANDO) null else d.situacao.rotulo to when (d.situacao) {
            SituacaoDisciplina.APROVADO, SituacaoDisciplina.DISPENSADO -> Widgets.Tom.BOM
            SituacaoDisciplina.REPROVADO_NOTA, SituacaoDisciplina.REPROVADO_FALTA -> Widgets.Tom.RUIM
            else -> Widgets.Tom.NEUTRO
        }
        val definitiva = d.notaFinal ?: r.notaFinal
        val semMedia = d.situacao == SituacaoDisciplina.TRANCADO || d.situacao == SituacaoDisciplina.DISPENSADO
        return NotasDaMateria(
            lista.filter { it.nota == null }.map { Widgets.Prova(it.id, m, it.nome, it.data) },
            Widgets.passar(m, r, d.regra, pendentes.map { Widgets.Pendente(it.nome, it.data, it.notaMaxima) }, encerrada),
            (definitiva ?: r.mediaParcial)?.takeIf { !semMedia }?.let { Widgets.Media(m, it, d.creditos, definitiva != null, it < d.mediaAprovacao) },
        )
    }

    /** O mesmo "Faltei hoje" da aba Faltas; [faltei] falso tira a falta de todas as aulas de hoje. */
    suspend fun faltarHoje(hoje: LocalDate, faltei: Boolean) {
        val semestre = semestres.atual().first() ?: return
        val ids = disciplinas.listaDoSemestre(semestre.id).filter { !it.arquivada }.map { it.id }.toSet()
        val aulas = frequencia.aulasDoSemestre(semestre.id).first()
        val mudar = if (faltei) aulasDeHojeSemFalta(aulas, ids, hoje)
        else aulas.filter { it.data == hoje && it.disciplinaId in ids && it.estado != EstadoAula.CANCELADA && MotorFrequencia.faltaRegistrada(it.info()) }
        mudar.forEach { frequencia.atualizarAula(marcarFalta(it, faltei)) }
    }
}
