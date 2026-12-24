package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** O que cada widget mostra, já em texto e ordem, igual no Android e no Windows. Cores em ARGB: os widgets são sempre escuros. */
object Widgets {
    const val VERDE = 0xFF1ED760.toInt()
    const val AMARELO = 0xFFFFB020.toInt()
    const val VERMELHO = 0xFFFF5C5C.toInt()
    const val TEXTO = 0xFFF3F3F6.toInt()
    const val APAGADO = 0xFF9898A6.toInt()

    /** As cores das matérias no tema escuro do app (Etiquetas.materias), na mesma ordem. */
    val CORES_MATERIAS = listOf(VERDE, 0xFF2AD4FF.toInt(), 0xFFA497FF.toInt(), 0xFFFF9F1C.toInt(), 0xFFFF6FB1.toInt(), AMARELO)

    fun cores(ids: Collection<Long>): Map<Long, Int> = ids.sorted().withIndex().associate { (i, id) -> id to CORES_MATERIAS[i % CORES_MATERIAS.size] }

    enum class Tom(val cor: Int) { NEUTRO(TEXTO), BOM(VERDE), ATENCAO(AMARELO), RUIM(VERMELHO) }

    data class Materia(val id: Long, val nome: String, val curto: String, val cor: Int)

    /** Tudo o que os widgets leem do banco, de uma vez. */
    data class Dados(
        val semestre: String?,
        val aulas: List<Aula>,
        val horarios: List<Horario>,
        /** Avaliações do semestre ainda sem nota. */
        val semNota: List<Prova>,
        val faltas: List<Faltas>,
        val passar: List<Passar>,
        val notas: Notas,
        val feriados: List<Feriado>,
        /** Faltas marcadas em cada dia. */
        val diasComFalta: Map<LocalDate, List<Falta>>,
        val hojeFalta: FaltaDeHoje,
    )

    data class Aula(val materia: Materia, val data: LocalDate, val inicio: LocalTime, val fim: LocalTime, val sala: String)
    data class Horario(val materia: Materia, val dia: DayOfWeek, val inicio: LocalTime, val fim: LocalTime, val sala: String)
    data class Prova(val id: Long, val materia: Materia, val nome: String, val data: LocalDate?)
    data class Feriado(val nome: String, val inicio: LocalDate, val fim: LocalDate)
    data class Falta(val materia: String, val horas: Int)

    /** O botão "Faltei hoje": some sem aula hoje e vira "Desfazer" quando todas já têm falta. */
    enum class FaltaDeHoje { SEM_AULA, MARCAR, DESFAZER }

    // ---------- textos ----------

    fun quando(hoje: LocalDate, dia: LocalDate): String = when (val n = ChronoUnit.DAYS.between(hoje, dia)) { 0L -> "hoje"; 1L -> "amanhã"; else -> "em $n dias" }

    /** Vermelho até amanhã, amarelo até 4 dias. */
    fun tomDoPrazo(hoje: LocalDate, dia: LocalDate): Tom = ChronoUnit.DAYS.between(hoje, dia).let { if (it <= 1) Tom.RUIM else if (it <= 4) Tom.ATENCAO else Tom.NEUTRO }

    fun duracao(minutos: Long): String = if (minutos < 60) "$minutos min" else "${minutos / 60}h" + (minutos % 60).let { if (it == 0L) "" else "%02d".format(it) }

    fun decimal(v: BigDecimal?, casas: Int, modo: RoundingMode = RoundingMode.HALF_UP): String = v?.setScale(casas, modo)?.toPlainString()?.replace('.', ',') ?: "—"

    private val DIAS = listOf("Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")
    fun nomeDoDia(d: LocalDate): String = DIAS[d.dayOfWeek.value - 1]
    private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
    fun mesCurto(d: LocalDate): String = MESES[d.monthValue - 1]
    fun diaMes(d: LocalDate): String = "%02d/%02d".format(d.dayOfMonth, d.monthValue)

    // ---------- aulas de hoje ----------

    enum class EstadoLinha { PASSOU, AGORA, DEPOIS }

    /** [falta]: quanto falta para terminar (agora) ou para começar (só na próxima aula). */
    data class LinhaAula(val aula: Aula, val estado: EstadoLinha, val falta: String?)
    data class AulasDoDia(val titulo: String, val dia: String, val linhas: List<LinhaAula>, val vazio: String?)

    /** As aulas de hoje; quando elas acabam, as do próximo dia com aula. */
    fun aulasDoDia(aulas: List<Aula>, feriados: List<Feriado>, agora: LocalDateTime): AulasDoDia {
        val hoje = agora.toLocalDate()
        val deHoje = aulas.filter { it.data == hoje }.sortedBy { it.inicio }
        if (deHoje.isEmpty()) feriados.firstOrNull { hoje >= it.inicio && hoje <= it.fim }?.let {
            return AulasDoDia("Aulas de hoje", nomeDoDia(hoje), emptyList(), "Hoje não tem aula: ${it.nome} 🎉")
        }
        val hora = agora.toLocalTime()
        if (deHoje.any { it.fim > hora }) {
            val proxima = deHoje.firstOrNull { it.inicio > hora }
            return AulasDoDia("Aulas de hoje", nomeDoDia(hoje), deHoje.map { a ->
                when {
                    a.fim <= hora -> LinhaAula(a, EstadoLinha.PASSOU, null)
                    a.inicio <= hora -> LinhaAula(a, EstadoLinha.AGORA, duracao(minutos(hora, a.fim)))
                    else -> LinhaAula(a, EstadoLinha.DEPOIS, if (a === proxima) duracao(minutos(hora, a.inicio)) else null)
                }
            }, null)
        }
        val dia = aulas.filter { it.data > hoje }.minOfOrNull { it.data }
            ?: return AulasDoDia("Aulas de hoje", nomeDoDia(hoje), emptyList(), "Nenhuma aula daqui para frente.")
        val ate = ChronoUnit.DAYS.between(hoje, dia)
        return AulasDoDia(
            if (ate == 1L) "Aulas de amanhã" else "Próximas aulas", nomeDoDia(dia) + if (ate > 6) ", ${diaMes(dia)}" else "",
            aulas.filter { it.data == dia }.sortedBy { it.inicio }.map { LinhaAula(it, EstadoLinha.DEPOIS, null) }, null,
        )
    }

    /** Minutos que faltam, arredondados para cima (faltando 30 s ainda é 1 min). */
    private fun minutos(de: LocalTime, ate: LocalTime): Long = (ChronoUnit.SECONDS.between(de, ate) + 59) / 60

    // ---------- avaliações ----------

    fun proximas(semNota: List<Prova>, hoje: LocalDate): List<Prova> = semNota.filter { it.data != null && it.data >= hoje }.sortedWith(compareBy({ it.data }, { it.materia.nome }))

    data class NotasALancar(val materia: Materia, val provas: List<Prova>)

    /** Avaliações que já aconteceram e estão sem nota, por matéria; primeiro a que tem mais. */
    fun aLancar(semNota: List<Prova>, hoje: LocalDate): List<NotasALancar> = semNota.filter { it.data != null && it.data <= hoje }
        .groupBy { it.materia }.map { (m, l) -> NotasALancar(m, l.sortedBy { it.data }) }
        .sortedWith(compareByDescending<NotasALancar> { it.provas.size }.thenBy { it.materia.nome })

    /** "Nenhuma nota pendente", com a próxima avaliação embaixo. */
    fun nadaALancar(semNota: List<Prova>, hoje: LocalDate): String = "Nenhuma nota pendente. 🎉" +
        (proximas(semNota, hoje.plusDays(1)).firstOrNull()?.let { "\nPróxima: ${it.nome} · ${it.materia.nome} · ${quando(hoje, it.data!!)}" } ?: "")

    // ---------- faltas ----------

    data class Faltas(val materia: Materia, val horas: Int, val incertas: Int, val limite: Int) {
        val uso: Double get() = (horas + incertas).toDouble() / limite
        val tom: Tom get() = if (uso >= 1) Tom.RUIM else if (uso >= 0.7) Tom.ATENCAO else Tom.BOM
        val texto: String get() = (limite - horas - incertas).let { "${horas}h de ${limite}h · " + if (it < 0) "passou" else "sobram ${it}h" }
    }

    fun ordenarFaltas(l: List<Faltas>): List<Faltas> = l.filter { it.limite > 0 }.sortedByDescending { it.uso }

    // ---------- notas ----------

    /** [atencao]: abaixo da média de aprovação. */
    data class Media(val materia: Materia, val valor: BigDecimal, val creditos: Int, val definitiva: Boolean, val atencao: Boolean)
    data class Notas(val crAcumulado: BigDecimal?, val crSemestre: BigDecimal?, val media: BigDecimal?, val parcial: Boolean, val materias: List<Media>)

    /** [crAcumulado] vem do histórico; o CR e a média do semestre usam o que já foi corrigido em cada matéria. */
    fun notas(crAcumulado: BigDecimal?, medias: List<Media>): Notas = Notas(
        crAcumulado,
        crSemestre = MotorCR.calcular(medias.filter { it.creditos > 0 }.map { MotorCR.Tentativa(it.valor, it.creditos) }),
        media = if (medias.isEmpty()) null else medias.sumOf { it.valor }.divide(BigDecimal(medias.size), 10, RoundingMode.HALF_UP),
        parcial = medias.any { !it.definitiva }, materias = medias.sortedByDescending { it.valor },
    )

    // ---------- para passar direto ----------

    enum class EstadoPassar { PRECISA, FINAL, SEM_AVALIACOES, GARANTIDO, ENCERRADA }
    data class Pendente(val nome: String, val data: LocalDate?, val maxima: BigDecimal)

    /** [precisa]: nota mínima na escala da avaliação, uma casa, arredondada para cima. */
    data class Minimo(val nome: String, val data: LocalDate?, val maxima: BigDecimal, val precisa: BigDecimal) {
        val maximaTexto: String get() = maxima.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString().replace('.', ',')
    }

    data class Passar(
        val materia: Materia, val meta: BigDecimal, val media: BigDecimal?, val estado: EstadoPassar,
        /** Só em [EstadoPassar.PRECISA]: quanto por cento é preciso tirar no que falta. */
        val porcento: Int?, val minimos: List<Minimo>, val texto: String, val tom: Tom,
    )

    /** [encerrada]: situação lançada quando a matéria já acabou; aí não há mais o que tirar. */
    fun passar(materia: Materia, r: ResultadoNotas, regra: RegraAprovacao, pendentes: List<Pendente>, encerrada: Pair<String, Tom>? = null): Passar {
        fun de(estado: EstadoPassar, texto: String, tom: Tom, porcento: Int? = null, minimos: List<Minimo> = emptyList()) =
            Passar(materia, regra.mediaAprovacao, r.notaFinal ?: r.mediaParcial, estado, porcento, minimos, texto, tom)
        if (encerrada != null) return de(EstadoPassar.ENCERRADA, encerrada.first, encerrada.second)
        val precisa = r.necessariaNasRestantes
        if (r.pendentes == 0) return when (r.situacao) {
            Situacao.APROVADO -> de(EstadoPassar.ENCERRADA, "Passou direto com ${decimal(r.mediaSemestre, 1, RoundingMode.DOWN)}", Tom.BOM)
            Situacao.EM_PROVA_FINAL -> r.notaNecessariaNaFinal!!.let {
                if (it > BigDecimal.TEN) de(EstadoPassar.ENCERRADA, "Nem com 10 na final dá para passar", Tom.RUIM)
                else de(EstadoPassar.ENCERRADA, "Precisa de ${decimal(it, 1, RoundingMode.UP)} na prova final", Tom.ATENCAO)
            }
            Situacao.APROVADO_NA_FINAL, Situacao.REPROVADO -> de(EstadoPassar.ENCERRADA, "${r.situacao.rotulo} com ${decimal(r.notaFinal, 1, RoundingMode.DOWN)}", if (r.situacao == Situacao.REPROVADO) Tom.RUIM else Tom.BOM)
            else -> de(EstadoPassar.SEM_AVALIACOES, "Cadastre as avaliações e os pesos", Tom.NEUTRO)
        }
        return when {
            precisa == null -> de(EstadoPassar.SEM_AVALIACOES, "Cadastre as avaliações e os pesos", Tom.NEUTRO)
            precisa.signum() <= 0 -> de(EstadoPassar.GARANTIDO, "Garantido: mesmo zerando fica com ${decimal(r.pontuacaoAcumulada, 2, RoundingMode.DOWN)}", Tom.BOM)
            precisa > BigDecimal.TEN -> {
                val chega = "Tirando tudo chega a ${decimal(r.maximoPossivel, 2, RoundingMode.DOWN)}"
                val naFinal = (regra.mediaMinimaFinal * BigDecimal(2) - r.maximoPossivel).max(BigDecimal.ZERO)
                de(EstadoPassar.FINAL, if (regra.temProvaFinal) "$chega: vai para a final (precisa de ${decimal(naFinal, 1, RoundingMode.UP)})" else "$chega: não alcança ${decimal(regra.mediaAprovacao, 1)}", Tom.RUIM)
            }
            else -> de(
                EstadoPassar.PRECISA, "", if (precisa > BigDecimal("8.5")) Tom.ATENCAO else Tom.NEUTRO, precisa.multiply(BigDecimal.TEN).setScale(0, RoundingMode.HALF_UP).toInt(),
                pendentes.sortedWith(compareBy(nullsLast()) { it.data }).map { Minimo(it.nome, it.data, it.maxima, precisa.multiply(it.maxima).divide(BigDecimal.TEN).setScale(1, RoundingMode.UP)) },
            )
        }
    }

    /** Primeiro o que ainda precisa de nota, da avaliação mais próxima para a mais distante; depois final, sem avaliações, garantidas e encerradas. */
    fun ordenarPassar(l: List<Passar>, hoje: LocalDate): List<Passar> =
        l.sortedWith(compareBy<Passar> { it.estado }.thenBy(nullsLast()) { p -> p.minimos.firstOrNull { it.data != null && it.data >= hoje }?.data })

    // ---------- grade da semana ----------

    /** Horas inteiras que a grade cobre e os dias (sábado só se tiver aula). Nulo sem horário. */
    data class Grade(val horaInicio: Int, val horaFim: Int, val dias: List<DayOfWeek>)

    fun grade(horarios: List<Horario>): Grade? {
        val l = horarios.filter { it.dia != DayOfWeek.SUNDAY }
        if (l.isEmpty()) return null
        val de = l.minOf { it.inicio.hour }
        val ate = l.maxOf { it.fim.hour + if (it.fim.minute > 0) 1 else 0 }
        return Grade(de, maxOf(ate, de + 1), DayOfWeek.entries.take(if (l.any { it.dia == DayOfWeek.SATURDAY }) 6 else 5))
    }

    /** "agora: Circ. II", "próxima às 10:00" ou nulo. */
    fun ladoDaGrade(horarios: List<Horario>, agora: LocalDateTime): String? {
        val hora = agora.toLocalTime()
        val hoje = horarios.filter { it.dia == agora.dayOfWeek }.sortedBy { it.inicio }
        return hoje.firstOrNull { it.inicio <= hora && hora < it.fim }?.let { "agora: ${it.materia.curto}" }
            ?: hoje.firstOrNull { it.inicio > hora }?.let { "próxima às ${it.inicio}" }
    }

    // ---------- calendários do mês ----------

    /** Semanas do mês, de domingo a sábado; nulo fora do mês. */
    fun semanas(mes: YearMonth): List<List<LocalDate?>> =
        (List<LocalDate?>(mes.atDay(1).dayOfWeek.value % 7) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }).chunked(7).map { it + List(7 - it.size) { null } }

    private val MESES_LONGOS = listOf("Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho", "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro")
    fun nomeDoMes(m: YearMonth): String = "${MESES_LONGOS[m.monthValue - 1]} de ${m.year}"

    fun eventosDoMes(mes: YearMonth): List<CalendarioUfes.Evento> = CalendarioUfes.eventos.filter { it.inicio <= mes.atEndOfMonth() && it.fim >= mes.atDay(1) }

    /** As [quantos] datas que cabem embaixo do mês: no mês atual, as que ainda não passaram vêm antes. */
    fun destaquesDoMes(mes: YearMonth, hoje: LocalDate, quantos: Int = 2): List<CalendarioUfes.Evento> =
        eventosDoMes(mes).sortedBy { if (YearMonth.from(hoje) == mes && it.fim < hoje) 1 else 0 }.take(quantos)

    // ---------- sites ----------

    fun hospedeiro(url: String): String = runCatching { java.net.URI(url).host }.getOrNull().orEmpty().removePrefix("www.")

    /** Cor fixa por endereço (hash do endereço vira o matiz). */
    fun corDoSite(texto: String): Int {
        var h = 2166136261L
        texto.forEach { h = ((h xor it.code.toLong()) * 16777619L) and 0xFFFFFFFFL }
        val matiz = Math.round(h % 997 * 137.508) % 360 / 60f
        val c = (1 - Math.abs(2 * 0.62f - 1)) * 0.68f
        val x = c * (1 - Math.abs(matiz % 2 - 1))
        val (r, g, b) = when (matiz.toInt()) { 0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x); 3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x) }
        fun canal(v: Float) = Math.round((v + 0.62f - c / 2) * 255)
        return (0xFF shl 24) or (canal(r) shl 16) or (canal(g) shl 8) or canal(b)
    }
}
