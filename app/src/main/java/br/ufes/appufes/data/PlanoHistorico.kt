package br.ufes.appufes.data

import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.LeitorHistorico
import kotlinx.coroutines.flow.first
import java.math.BigDecimal

/** Parte do importador de histórico que não depende do Android: usada pelo celular e pelo PC. */
object PlanoHistorico {
    enum class Acao { NOVA, ATUALIZA, IGUAL }

    data class Mudanca(val linha: LeitorHistorico.Linha, val acao: Acao, val nome: String, val existente: Disciplina?, val novaSituacao: SituacaoDisciplina?, val novaNota: BigDecimal?)

    /** Situação do app para cada sigla; siglas fora daqui (AD, AL, ASC, IN, TR) não mudam nada e aparecem como ignoradas. */
    fun situacao(sigla: String): SituacaoDisciplina? = when (sigla) {
        "AP" -> SituacaoDisciplina.APROVADO
        "RN" -> SituacaoDisciplina.REPROVADO_NOTA
        "RF", "IF" -> SituacaoDisciplina.REPROVADO_FALTA
        "MT" -> SituacaoDisciplina.CURSANDO
        "DI", "AE" -> SituacaoDisciplina.DISPENSADO
        "CA", "CAN" -> SituacaoDisciplina.TRANCADO
        else -> null
    }

    /**
     * Casa cada linha com uma matéria já cadastrada: pelo código ou pelo nome, primeiro no mesmo semestre e depois numa
     * matéria de outro semestre que o histórico não cita (semestre que o app adivinhou errado). Nada é gravado aqui.
     */
    suspend fun planejar(sd: SemestreDao, dd: DisciplinaDao, r: LeitorHistorico.Resultado): List<Mudanca> {
        val semestres = sd.todos().first().associateBy { it.id }
        val todas = dd.todas()
        val usadas = mutableSetOf<Long>()
        val citadas = r.linhas.map { it.semestre to CatalogoCurso.chave(nomeNoApp(it)) }.toSet()
        return r.linhas.mapNotNull { l ->
            val sit = situacao(l.situacao) ?: return@mapNotNull null
            val nome = nomeNoApp(l)
            val chave = CatalogoCurso.chave(nome)
            fun casa(d: Disciplina) = d.id !in usadas && (d.codigo.equals(l.codigo, true) || CatalogoCurso.chave(d.nome) == chave)
            val d = todas.firstOrNull { casa(it) && semestres[it.semestreId]?.nome == l.semestre }
                ?: todas.firstOrNull { casa(it) && (semestres[it.semestreId]?.nome to CatalogoCurso.chave(it.nome)) !in citadas }
            d?.let { usadas += it.id }
            // Matriculado (MT) não tem média: mantém a nota que o app já tem.
            val nota = if (sit == SituacaoDisciplina.CURSANDO) d?.notaFinal else l.media
            val mesmaNota = if (nota == null || d?.notaFinal == null) nota == d?.notaFinal else nota.compareTo(d.notaFinal) == 0
            val igual = d != null && d.situacao == sit && mesmaNota &&
                d.creditos == l.creditos && d.cargaHoraria == l.cargaHoraria && d.codigo == l.codigo && semestres[d.semestreId]?.nome == l.semestre
            Mudanca(l, if (d == null) Acao.NOVA else if (igual) Acao.IGUAL else Acao.ATUALIZA, d?.nome ?: nome, d, sit, nota)
        }
    }

    private fun nomeNoApp(l: LeitorHistorico.Linha) = CatalogoCurso.buscar(l.codigo, l.nome)?.nome ?: LeitorHistorico.nomeLegivel(l.nome)

    /** Grava as mudanças (chame dentro de uma transação). Só muda código, créditos, CH, situação, nota e semestre; avaliações, faltas e o resto ficam. */
    suspend fun aplicar(sd: SemestreDao, dd: DisciplinaDao, mudancas: List<Mudanca>): Int {
        var n = 0
        for (m in mudancas) {
            if (m.acao == Acao.IGUAL) continue
            val sid = sd.porNome(m.linha.semestre)?.id ?: sd.inserir(Semestre(nome = m.linha.semestre))
            val base = m.existente ?: Disciplina(
                semestreId = sid, nome = m.nome,
                optativa = CatalogoCurso.buscar(m.linha.codigo, m.linha.nome)?.optativa ?: false,
            )
            val d = base.copy(
                semestreId = sid, codigo = m.linha.codigo, creditos = m.linha.creditos, cargaHoraria = m.linha.cargaHoraria,
                situacao = m.novaSituacao ?: base.situacao, notaFinal = m.novaNota,
            )
            if (m.existente == null) dd.inserir(d) else dd.atualizar(d)
            n++
        }
        return n
    }
}
