package br.ufes.appufes.dominio

import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Lê a oferta da UFES em dois formatos de PDF (texto por linha): "Oferta de Disciplinas por Curso (Modelo Ufes)", do
 * Portal do Aluno, que traz um ou vários cursos; e o antigo "Relatório Oferta" do colegiado. Dá a disciplina, período da
 * matriz, CH, turmas, vagas e horários. [ler] escolhe o formato pelo cabeçalho.
 */
object LeitorOferta {
    data class Turma(val turma: String, val ofertadas: String, val ocupadas: Int, val disponiveis: Int, val docente: String, val blocos: List<Planejador.Bloco>)
    data class Disciplina(val codigo: String, val nome: String, val periodo: Int?, val cargaHoraria: Int, val turmas: List<Turma>) {
        val optativa get() = periodo == null
    }
    /** [cursos]: nomes dos cursos do PDF do Portal (vazio no formato antigo). Não é guardado no banco. */
    data class Oferta(val semestre: String?, val disciplinas: List<Disciplina>, val cursos: List<String> = emptyList())

    private val CODIGO = Regex("""([A-Z]{3}\d{5})\s*-\s*(.*)""")
    // [período] [CÓDIGO - NOME] CH turma [N] escopo situação ofertadas ocupadas disponíveis [dia início fim] [docente]
    private val DADOS = Regex(
        """^(?:(\d{1,2})\s+)?(?:([A-Z]{3}\d{5})\s*-\s*(.+?)\s+)?(\d{2,3})\s+(\d{2}\.\d+)\s+(?:N\s+)?(\d)\s+([SAMHLI])\s+(\d+(?:-\d+)?)\s+(\d+)\s+(\d+)""" +
            """(?:\s+(Seg|Ter|Qua|Qui|Sex|S[áa]b|Dom)\s+(\d{1,2}:\d{2})\s+(\d{1,2}:\d{2}))?\s*(.*)$""",
    )
    private val DIAS = mapOf("seg" to DayOfWeek.MONDAY, "ter" to DayOfWeek.TUESDAY, "qua" to DayOfWeek.WEDNESDAY, "qui" to DayOfWeek.THURSDAY,
        "sex" to DayOfWeek.FRIDAY, "sab" to DayOfWeek.SATURDAY, "sáb" to DayOfWeek.SATURDAY, "dom" to DayOfWeek.SUNDAY)
    private val SEMESTRE = Regex("""\|\s*(\d{4})\s*\|\s*(\d)º\s*Semestre""")
    private val CONTINUACAO = Regex("""^(\D+?)\s+(\d{2,3}\s+\d{2}\.\d.*)$""")
    private val CABECALHO = Regex("""^(Relatório Oferta|Vagas|Período|Ofertadas|Escopo:|Situação:)""")

    private class Montando(val codigo: String, var nome: String, var periodo: Int? = null, var ch: Int = 0) {
        // turma -> (dados da linha, blocos)
        val turmas = linkedMapOf<String, Pair<Turma, MutableList<Planejador.Bloco>>>()
        var linhas = 0
        var periodoDoCurso = false
    }

    fun ler(linhas: List<String>): Oferta =
        if (linhas.any { PORTAL_TITULO.containsMatchIn(it) }) lerPortal(linhas) else lerColegiado(linhas)

    private val PORTAL_TITULO = Regex("""Oferta de Disciplinas por Curso""")
    private val PORTAL_CURSO = Regex("""^Nome do Curso:\s*(.+?)\s+Per\S*odo:\s*(\d{4})/(\d)""")
    private val PORTAL_DISCIPLINA = Regex("""^(\d{1,2})\s+([A-Z]{3}\d{5})\s+(.+?)\s+CH Total\s+(\d+)$""")
    // turma [N] escopo curso... ofertadas aumentadas ocupadas disponíveis docente situação
    private val PORTAL_TURMA = Regex("""^(\S+)(?:\s+[NMV])?\s+[1-5]\s+(.+?)\s+(\d+)\s+(-?\d+)\s+(\d+)\s+(-?\d+)\s+(.*?)\s+[A-Z]$""")
    private val PORTAL_HORARIO = Regex("""^(Segunda|Ter\S*a|Quarta|Quinta|Sexta|S\S*bado|Domingo)\S*\s+(\d{1,2}:\d{2})\s+(\d{1,2}:\d{2})$""")

    /** Formato do Portal: cabeçalho da disciplina, tabela de turmas e uma linha de horário por bloco. Período 99 = optativa. */
    private fun lerPortal(linhas: List<String>): Oferta {
        var semestre: String? = null
        val cursos = linkedSetOf<String>()
        val feitas = linkedMapOf<String, Montando>()
        var atual: Montando? = null
        var curso: String? = null
        var periodoBloco: Int? = null
        var turma: Pair<Turma, MutableList<Planejador.Bloco>>? = null
        for (bruta in linhas) {
            val l = bruta.trim().replace(Regex("\\s+"), " ")
            PORTAL_CURSO.find(l)?.let { c -> curso = c.groupValues[1]; cursos += curso!!; if (semestre == null) semestre = "${c.groupValues[2]}/${c.groupValues[3]}"; return@let }
            PORTAL_DISCIPLINA.find(l)?.let { d ->
                val g = d.groupValues
                periodoBloco = g[1].toInt().takeIf { it != 99 }
                atual = feitas.getOrPut(g[2]) { Montando(g[2], g[3], periodoBloco, g[4].toInt()) }
                turma = null
                return@let
            } ?: run {
                val m = atual ?: return@run
                PORTAL_TURMA.find(l)?.let { t ->
                    val g = t.groupValues
                    val aum = g[4].toInt()
                    // O mesmo código aparece em vários períodos (um por currículo); vale o do bloco com turma do curso do PDF.
                    if (!m.periodoDoCurso && curso != null && g[2].startsWith(curso)) { m.periodoDoCurso = true; m.periodo = periodoBloco }
                    turma = m.turmas.getOrPut(g[1]) {
                        Turma(g[1], if (aum != 0) "${g[3]}${if (aum > 0) "+" else ""}$aum" else g[3], g[5].toInt(), g[6].toInt().coerceAtLeast(0), g[7].trim(), emptyList()) to mutableListOf()
                    }
                } ?: PORTAL_HORARIO.find(l)?.let { h ->
                    val dia = DIAS[h.groupValues[1].take(3).lowercase()]
                    val ini = runCatching { LocalTime.parse(h.groupValues[2].padStart(5, '0')) }.getOrNull()
                    val fim = runCatching { LocalTime.parse(h.groupValues[3].padStart(5, '0')) }.getOrNull()
                    if (dia != null && ini != null && fim != null && fim > ini) turma?.second?.add(Planejador.Bloco(dia, ini, fim))
                }
            }
        }
        return Oferta(semestre, feitas.values.map { m ->
            Disciplina(m.codigo, nomeLegivel(m.nome), m.periodo, m.ch, m.turmas.values.map { (t, b) -> t.copy(blocos = juntar(b)) })
        }.filter { it.turmas.isNotEmpty() }, cursos.toList())
    }

    private fun lerColegiado(linhas: List<String>): Oferta {
        val semestre = linhas.firstNotNullOfOrNull { SEMESTRE.find(it) }?.let { "${it.groupValues[1]}/${it.groupValues[2]}" }
        val feitas = mutableListOf<Montando>()
        var atual: Montando? = null
        for (bruta in linhas) {
            val l = bruta.trim().replace(Regex("\\s+"), " ")
            if (l.isEmpty() || CABECALHO.containsMatchIn(l)) continue
            var d = DADOS.find(l)
            // PDFBox: o fim do nome longo vem na frente da linha de dados ("ELÉTRICA 30 06.1 N 1 M ...").
            if (d == null && atual != null && atual.linhas == 0) CONTINUACAO.find(l)?.let { c ->
                DADOS.find(c.groupValues[2])?.let { atual.nome += " " + c.groupValues[1]; d = it }
            }
            if (d == null) {
                val c = CODIGO.find(l)
                when {
                    c != null && c.range.first <= 4 -> atual = Montando(c.groupValues[1], c.groupValues[2].trim(), l.substring(0, c.range.first).trim().toIntOrNull()).also { feitas += it }
                    // Continuação do nome: vem logo depois da primeira linha de dados.
                    atual != null && atual.linhas == 1 && l.none { it.isDigit() } -> atual.nome += " $l"
                }
                continue
            }
            val g = d!!.groupValues
            if (g[2].isNotEmpty()) atual = Montando(g[2], g[3].trim()).also { feitas += it }
            val m = atual ?: continue
            m.linhas++
            if (g[1].isNotEmpty()) m.periodo = g[1].toInt()
            m.ch = g[4].toInt()
            val chaveTurma = g[5]
            val turma = m.turmas.getOrPut(chaveTurma) {
                Turma(chaveTurma, g[8], g[9].toInt(), g[10].toInt(), g[14].trim(), emptyList()) to mutableListOf()
            }
            if (g[11].isNotEmpty()) {
                val dia = DIAS[g[11].lowercase()]
                val ini = runCatching { LocalTime.parse(g[12].padStart(5, '0')) }.getOrNull()
                val fim = runCatching { LocalTime.parse(g[13].padStart(5, '0')) }.getOrNull()
                if (dia != null && ini != null && fim != null && fim > ini) turma.second += Planejador.Bloco(dia, ini, fim)
            }
            if (turma.first.docente.isEmpty() && g[14].isNotBlank()) m.turmas[chaveTurma] = turma.first.copy(docente = g[14].trim()) to turma.second
        }
        return Oferta(semestre, feitas.map { m ->
            Disciplina(m.codigo, nomeLegivel(m.nome), m.periodo, m.ch, m.turmas.values.map { (t, b) -> t.copy(blocos = juntar(b)) })
        }.filter { it.turmas.isNotEmpty() })
    }

    /** Junta blocos colados do mesmo dia (09–11 e 11–12 viram 09–12). */
    private fun juntar(blocos: List<Planejador.Bloco>): List<Planejador.Bloco> =
        blocos.sortedWith(compareBy({ it.dia }, { it.inicio })).fold(mutableListOf()) { acc, b ->
            val u = acc.lastOrNull()
            if (u != null && u.dia == b.dia && !b.inicio.isAfter(u.fim)) acc[acc.lastIndex] = u.copy(fim = maxOf(u.fim, b.fim)) else acc += b
            acc
        }

    private val MINUSCULAS = setOf("de", "da", "do", "das", "dos", "e", "a", "o", "em", "à", "às", "para", "por", "com")
    private val ROMANOS = Regex("^(I|II|III|IV|V|VI)$")

    /** "INTRODUÇÃO À ENGENHARIA ELÉTRICA" → "Introdução à Engenharia Elétrica". */
    fun nomeLegivel(nome: String): String = nome.trim().split(" ").filter { it.isNotEmpty() }.mapIndexed { i, p ->
        val baixa = p.lowercase()
        when {
            ROMANOS.matches(p.uppercase()) -> p.uppercase()
            i > 0 && baixa in MINUSCULAS -> baixa
            else -> baixa.replaceFirstChar { it.uppercase() }
        }
    }.joinToString(" ")
}
