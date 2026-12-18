package br.ufes.appufes.dominio

import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.math.abs

/**
 * Lê a grade do PDF "Horário Individual" do Portal do Aluno da UFES a partir das palavras e suas posições.
 * A grade tem os dias nas colunas e faixas de uma hora nas linhas; o nome da matéria pode quebrar em várias linhas
 * (às vezes no meio da palavra, como "ELETROMAGNETISM" + "OI").
 */
object LeitorHorario {
    /** Uma palavra do PDF; coordenadas com y crescendo para baixo. */
    data class Palavra(val texto: String, val x0: Double, val y0: Double, val x1: Double, val y1: Double) {
        val cx get() = (x0 + x1) / 2
        val cy get() = (y0 + y1) / 2
    }

    data class Bloco(val dia: DayOfWeek, val inicio: LocalTime, val fim: LocalTime) {
        val horas: Int get() = (java.time.Duration.between(inicio, fim).toMinutes() / 60).toInt()
    }

    data class MateriaLida(
        /** Texto como está no PDF (com as quebras juntadas por espaço). */
        val textoPdf: String,
        /** Item da matriz do curso, quando o nome bate. */
        val catalogo: CatalogoCurso.Item?,
        val blocos: List<Bloco>,
    ) {
        val nome: String get() = catalogo?.nome ?: textoPdf.lowercase().split(" ").joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
        val horasSemanais: Int get() = blocos.sumOf { it.horas }
        /** Carga horária do semestre deduzida da grade: horas semanais × 15 semanas (ex.: 4 h/semana = 60 h). */
        val cargaHoraria: Int get() = horasSemanais * SEMANAS
    }

    data class Resultado(val semestre: String?, val materias: List<MateriaLida>)

    const val SEMANAS = 15

    private val DIAS = mapOf(
        "segunda" to DayOfWeek.MONDAY, "terca" to DayOfWeek.TUESDAY, "quarta" to DayOfWeek.WEDNESDAY,
        "quinta" to DayOfWeek.THURSDAY, "sexta" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY, "domingo" to DayOfWeek.SUNDAY,
    )
    private val FAIXA = Regex("""^(\d{2}):(\d{2})-(\d{2}):(\d{2})$""")
    private val PERIODO = Regex("""(\d)\s*º\s*Semestre\s*-\s*(\d{4})""")

    fun ler(palavras: List<Palavra>): Resultado {
        val dias = palavras.mapNotNull { p ->
            DIAS[CatalogoCurso.chave(p.texto).substringBefore(" ")]?.takeIf { p.texto.contains("-Feira", true) || it.value >= 6 }?.let { it to p }
        }.sortedBy { it.second.cx }
        val faixas = palavras.mapNotNull { p ->
            FAIXA.matchEntire(p.texto)?.groupValues?.let { g -> Triple(LocalTime.of(g[1].toInt(), g[2].toInt()), LocalTime.of(g[3].toInt(), g[4].toInt()), p) }
        }.sortedBy { it.third.cy }
        require(dias.isNotEmpty() && faixas.size >= 2) { "Este PDF não parece um Horário Individual da UFES: não achei os dias e as faixas de horário." }

        val meiaFaixa = (faixas.last().third.cy - faixas.first().third.cy) / (faixas.size - 1) / 2
        val topo = faixas.first().third.cy - meiaFaixa
        val base = faixas.last().third.cy + meiaFaixa
        val margemEsquerda = faixas.maxOf { it.third.x1 }
        val usadas = (dias.map { it.second } + faixas.map { it.third }).toSet()

        // Cada palavra da grade vai para o dia de coluna mais próxima e a faixa de linha mais próxima.
        val celulas = palavras.filter { it !in usadas && it.cy in topo..base && it.x0 >= margemEsquerda }
            .groupBy { p -> dias.minBy { abs(it.second.cx - p.cx) }.first to faixas.minBy { abs(it.third.cy - p.cy) } }
            .mapValues { (_, ps) -> ps.sortedWith(compareBy({ Math.round(it.cy) }, { it.x0 })).joinToString(" ") { it.texto } }

        // Faixas seguidas da mesma matéria no mesmo dia viram um bloco só.
        val blocos = mutableMapOf<String, MutableList<Bloco>>()
        for ((dia, _) in dias) {
            var aberto: Pair<String, Bloco>? = null
            for (f in faixas) {
                val texto = celulas[dia to f]
                val atual = aberto
                if (atual != null && texto == atual.first && atual.second.fim == f.first) {
                    aberto = atual.first to atual.second.copy(fim = f.second)
                } else {
                    atual?.let { blocos.getOrPut(it.first) { mutableListOf() } += it.second }
                    aberto = texto?.let { it to Bloco(dia, f.first, f.second) }
                }
            }
            aberto?.let { blocos.getOrPut(it.first) { mutableListOf() } += it.second }
        }

        val textoTodo = palavras.sortedWith(compareBy({ Math.round(it.cy) }, { it.x0 })).joinToString(" ") { it.texto }
        val semestre = PERIODO.find(textoTodo)?.let { "${it.groupValues[2]}/${it.groupValues[1]}" }
        val materias = blocos.map { (texto, bs) -> MateriaLida(texto, CatalogoCurso.buscar(null, texto), bs.sortedWith(compareBy({ it.dia }, { it.inicio }))) }
            .sortedBy { it.nome }
        return Resultado(semestre, materias)
    }
}
