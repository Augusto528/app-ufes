package br.ufes.appufes.desktop

import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResumoWidget
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDateTime

/** As linhas do ícone na bandeja: as mesmas do widget do celular (WidgetResumo.dados), com todos os itens. */
suspend fun resumoBandeja(banco: BancoPc, agora: LocalDateTime = LocalDateTime.now()): List<String> {
    val itens = ResumoWidget.Item.entries.toSet() - ResumoWidget.Item.AULAS_HOJE
    val todas = banco.disciplinas().todas()
    val cr = MotorCR.calcular(
        todas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
            .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) },
    )
    val s = banco.semestres().atual().first()
        ?: return ResumoWidget.linhas(agora, emptyList(), emptyList(), emptyList(), setOf(ResumoWidget.Item.CR), cr) + "Nenhum semestre atual"
    val materias = banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada }
    val nomes = materias.associate { it.id to it.nome }
    val aulas = banco.frequencia().aulasDoSemestre(s.id).first()
    val proximas = aulas.filter { it.estado == EstadoAula.PREVISTA && it.disciplinaId in nomes }
        .map { ResumoWidget.Aula(nomes.getValue(it.disciplinaId), it.data, it.inicio, materias.first { m -> m.id == it.disciplinaId }.sala) }
    val provas = materias.flatMap { d ->
        banco.avaliacoes().listaDaDisciplina(d.id).filter { it.data != null && it.nota == null }.map { ResumoWidget.Prova(d.nome, it.nome, it.data!!) }
    }
    val folgas = materias.filter { it.cargaHoraria > 0 }.mapNotNull { d ->
        val dela = aulas.filter { it.disciplinaId == d.id }
        if (dela.isEmpty()) null
        else ResumoWidget.Folga(d.nome, MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora).faltasRestantes)
    }
    val necessarias = materias.filter { it.situacao == SituacaoDisciplina.CURSANDO }.mapNotNull { d ->
        val cfg = configNotas(d, banco.categorias().listaDaDisciplina(d.id), banco.categorias().listaExtras(d.id))
        val r = MotorNotas.calcular(banco.avaliacoes().listaDaDisciplina(d.id).map { it.item() }, d.regra, config = cfg)
        r.notaNecessariaNaFinal?.let { ResumoWidget.Necessaria(d.nome, it, true) }
            ?: r.necessariaNasRestantes?.let { ResumoWidget.Necessaria(d.nome, it, false) }
    }
    return ResumoWidget.linhas(agora, proximas, provas, folgas, itens, cr, necessarias)
}
