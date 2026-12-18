package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** As linhas do widget, uma por item escolhido, na ordem de [Item]. */
object ResumoWidget {
    enum class Item(val rotulo: String) {
        PROXIMA_AULA("Próxima aula"), AULAS_HOJE("Aulas de hoje"), PROXIMA_PROVA("Próxima prova"),
        FALTAS("Faltas restantes"), CR("CR acumulado"), NOTA_NECESSARIA("Nota necessária"),
    }

    val PADRAO = setOf(Item.PROXIMA_AULA, Item.PROXIMA_PROVA, Item.FALTAS)

    /** Guarda a escolha como "PROXIMA_AULA,CR". Nomes desconhecidos são ignorados; vazio ou nulo dá o padrão. */
    fun ler(texto: String?): Set<Item> =
        texto?.split(',')?.mapNotNull { n -> Item.entries.firstOrNull { it.name == n } }?.toSet()?.ifEmpty { null } ?: PADRAO

    fun gravar(itens: Set<Item>): String = Item.entries.filter { it in itens }.joinToString(",") { it.name }

    data class Aula(val materia: String, val data: LocalDate, val inicio: LocalTime, val sala: String)
    data class Prova(val materia: String, val nome: String, val data: LocalDate)
    data class Folga(val materia: String, val restantes: Int)
    /** Média que falta nas avaliações restantes, ou nota na prova final quando [naFinal]. */
    data class Necessaria(val materia: String, val valor: BigDecimal, val naFinal: Boolean)

    fun linhas(
        agora: LocalDateTime, aulas: List<Aula>, provas: List<Prova>, folgas: List<Folga>,
        itens: Set<Item> = PADRAO, cr: BigDecimal? = null, necessarias: List<Necessaria> = emptyList(),
    ): List<String> {
        val hoje = agora.toLocalDate()
        fun quando(d: LocalDate) = when (ChronoUnit.DAYS.between(hoje, d)) {
            0L -> "hoje"; 1L -> "amanhã"
            else -> "%02d/%02d".format(d.dayOfMonth, d.monthValue)
        }
        // Igual ao card da matéria: até duas casas.
        fun nota(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().let { if (it.scale() < 1) it.setScale(1) else it }
            .toPlainString().replace('.', ',')
        return Item.entries.filter { it in itens }.map { item ->
            when (item) {
                Item.PROXIMA_AULA -> aulas.filter { LocalDateTime.of(it.data, it.inicio) >= agora }.minByOrNull { LocalDateTime.of(it.data, it.inicio) }
                    ?.let { "Aula: ${it.materia}, ${quando(it.data)} ${it.inicio}" + if (it.sala.isNotBlank()) " · ${it.sala}" else "" } ?: "Sem próximas aulas"
                Item.AULAS_HOJE -> aulas.filter { it.data == hoje }.sortedBy { it.inicio }
                    .ifEmpty { null }?.joinToString(", ", "Hoje: ") { "${it.materia} ${it.inicio}" } ?: "Sem aulas hoje"
                Item.PROXIMA_PROVA -> provas.filter { it.data >= hoje }.minByOrNull { it.data }
                    ?.let { "Prova: ${it.nome} de ${it.materia}, ${quando(it.data)}" } ?: "Nenhuma avaliação com data"
                Item.FALTAS -> folgas.minByOrNull { it.restantes }?.let {
                    if (it.restantes <= 0) "Faltas: limite atingido em ${it.materia}" else "Faltas: pode faltar mais ${it.restantes} h em ${it.materia}"
                } ?: "Faltas: sem dados"
                // Duas casas sem arredondar, como no histórico da UFES.
                Item.CR -> cr?.let { "CR: " + it.setScale(2, RoundingMode.DOWN).toPlainString().replace('.', ',') } ?: "CR: sem notas"
                Item.NOTA_NECESSARIA -> necessarias.maxWithOrNull(compareBy<Necessaria> { it.naFinal }.thenBy { it.valor })?.let {
                    if (it.naFinal) "Nota: precisa de ${nota(it.valor)} na final de ${it.materia}" else "Nota: precisa de média ${nota(it.valor)} no que falta em ${it.materia}"
                } ?: "Nota: nada pendente"
            }
        }
    }
}
