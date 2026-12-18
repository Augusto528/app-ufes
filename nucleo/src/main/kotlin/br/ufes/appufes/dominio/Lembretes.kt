package br.ufes.appufes.dominio

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Quais avisos de avaliação mandar hoje: 3 dias e 1 dia antes. Avaliação com nota já lançada não avisa. */
object Lembretes {
    data class Avaliacao(val id: Long, val nome: String, val materia: String, val data: LocalDate, val temNota: Boolean)
    data class Aviso(val chave: String, val titulo: String, val texto: String)

    /**
     * [jaAvisados]: chaves já enviadas. Se o celular atrasou a verificação (ex.: estava desligado no dia certo),
     * manda o aviso mais próximo que ainda faz sentido, uma vez só.
     */
    fun devidos(hoje: LocalDate, avaliacoes: List<Avaliacao>, jaAvisados: Set<String>): List<Aviso> = avaliacoes.mapNotNull { a ->
        if (a.temNota) return@mapNotNull null
        val faltam = ChronoUnit.DAYS.between(hoje, a.data)
        val marco = when (faltam) { 2L, 3L -> 3; 0L, 1L -> 1; else -> return@mapNotNull null }
        val chave = "${a.id}-${a.data}-$marco"
        if (chave in jaAvisados) return@mapNotNull null
        val quando = when (faltam) { 0L -> "hoje"; 1L -> "amanhã"; else -> "em $faltam dias" }
        Aviso(chave, "${a.nome} de ${a.materia} $quando", "Dia ${a.data.dayOfMonth.toString().padStart(2, '0')}/${a.data.monthValue.toString().padStart(2, '0')}.")
    }

    private val DIA = java.time.format.DateTimeFormatter.ofPattern("EEE dd", java.util.Locale.forLanguageTag("pt-BR"))

    /** Semana de provas: duas ou mais avaliações sem nota nos próximos 7 dias. Avisa uma vez por semana (segunda a domingo). */
    fun semanaDeProvas(hoje: LocalDate, avaliacoes: List<Avaliacao>, jaAvisados: Set<String>): Aviso? {
        val proximas = avaliacoes.filter { !it.temNota && !it.data.isBefore(hoje) && it.data.isBefore(hoje.plusDays(7)) }.sortedBy { it.data }
        if (proximas.size < 2) return null
        val chave = "semana-${hoje.with(java.time.DayOfWeek.MONDAY)}"
        if (chave in jaAvisados) return null
        return Aviso(chave, "Semana de provas: ${proximas.size} avaliações em 7 dias",
            proximas.joinToString(" · ") { "${it.nome} de ${it.materia} (${it.data.format(DIA)})" })
    }

    /** Resumo do domingo: a semana que começa amanhã. [aulas]: quantas aulas previstas; [folgaMinima]: matéria com menos faltas sobrando. */
    fun resumoDomingo(hoje: LocalDate, avaliacoes: List<Avaliacao>, aulas: Int, folgaMinima: Pair<String, Int>?, jaAvisados: Set<String>): Aviso? {
        if (hoje.dayOfWeek != java.time.DayOfWeek.SUNDAY) return null
        val chave = "domingo-$hoje"
        if (chave in jaAvisados) return null
        val semana = avaliacoes.filter { !it.temNota && it.data.isAfter(hoje) && !it.data.isAfter(hoje.plusDays(7)) }.sortedBy { it.data }
        val partes = listOfNotNull(
            if (aulas > 0) "$aulas ${if (aulas == 1) "aula" else "aulas"}" else null,
            if (semana.isEmpty()) "nenhuma avaliação" else semana.joinToString(", ") { "${it.nome} de ${it.materia} (${it.data.format(DIA)})" },
            folgaMinima?.let { (m, h) -> if (h <= 0) "$m: sem faltas sobrando" else "$m: pode faltar mais $h h" },
        )
        return Aviso(chave, "Sua semana", partes.joinToString(" · "))
    }

    /** Estudo de hoje pela agenda automática, uma vez por dia. */
    fun estudoDoDia(hoje: LocalDate, blocos: List<AgendaEstudo.Bloco>, jaAvisados: Set<String>): Aviso? {
        val deHoje = blocos.filter { it.dia == hoje }
        val chave = "estudo-$hoje"
        if (deHoje.isEmpty() || chave in jaAvisados) return null
        val total = deHoje.sumOf { it.horas }
        return Aviso(chave, "Estudo de hoje: $total h",
            deHoje.joinToString(" · ") { b -> "${b.horas} h de ${b.materia} (${b.avaliacao} ${if (b.faltamDias == 0) "hoje" else if (b.faltamDias == 1) "amanhã" else "em ${b.faltamDias} dias"})" })
    }
}
