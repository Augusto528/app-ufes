package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Lê o texto do "Plano de Ensino" da UFES e tira as avaliações com seus pesos da seção
 * "Critérios / Processo de avaliação". Cada professor escreve de um jeito; tenta, nesta ordem:
 * 1. fórmulas (ex.: "MP = (N1 + N2)/2" e "N1 = 0,3*TE1 + 0,7*P1"), resolvidas até os pesos de cada avaliação;
 * 2. porcentagens ("P1 (30%)", "Trabalho: 20%");
 * 3. "peso N".
 * O que não der para entender fica vazio, para o usuário cadastrar: nada é inventado.
 */
object LeitorPlano {
    data class AvaliacaoLida(val nome: String, val peso: BigDecimal, val tipo: TipoAvaliacao)

    data class Resultado(
        val codigo: String?,
        val disciplina: String?,
        val avaliacoes: List<AvaliacaoLida>,
        /** Média que dispensa a prova final, se o plano disser (ex.: "MP >= 6,7"). */
        val mediaAprovacao: BigDecimal?,
        /** Como os pesos foram achados, para mostrar ao usuário. */
        val origem: String,
        /** Trecho do plano sobre avaliação, para conferência. */
        val trecho: String,
        val extras: Extras = Extras(),
        /** Nome da avaliação -> data, quando o plano traz o cronograma. */
        val datas: Map<String, java.time.LocalDate> = emptyMap(),
    )

    /** Outras informações do plano. Nulo/vazio = o plano não traz; a tela simplesmente não mostra. */
    data class Extras(
        val professor: String? = null,
        val turma: String? = null,
        val creditos: Int? = null,
        val cargaHoraria: Int? = null,
        /** Teórica, exercício, laboratório (horas). */
        val distribuicao: Triple<Int, Int, Int>? = null,
        val preRequisitos: List<String> = emptyList(),
        /** Tópico e horas (quando o plano diz). */
        val topicos: List<Pair<String, Int?>> = emptyList(),
        val formulaFinal: String? = null,
        val pontosExtras: String? = null,
        /** Nome da avaliação -> assunto cobrado. */
        val assuntos: Map<String, String> = emptyMap(),
        val bibliografia: String? = null,
    )

    private val MC = MathContext(20)
    private val FIM_SECAO = Regex("""(?im)^\s*(FREQU[ÊE]NCIA|Bibliografia|Cronograma|Observa[çc][ãa]o|Refer[êe]ncias)""")
    private val INICIO_SECAO = Regex("""(?i)(Crit[ée]rios\s*/?\s*Processo de avalia[çc][ãa]o[^:\n]*:?|Avalia[çc][ãa]o da Aprendizagem\s*:?)""")
    /** Variáveis que são a prova final: a média parcial não pode depender delas. */
    private val FINAIS = setOf("PF", "PROVAFINAL", "EF", "EXAMEFINAL")

    fun ler(textoBruto: String, hoje: java.time.LocalDate = java.time.LocalDate.now()): Resultado {
        // Tira o rodapé repetido das páginas ("PLANO DE ENSINO - UFES ... Página 1 de 3").
        val texto = textoBruto.lines().filterNot { Regex("""(?i)PLANO DE ENSINO - UFES.*P[áa]gina \d+""").containsMatchIn(it) }.joinToString("\n")
        val codigo = Regex("""C[óo]digo:\s*([A-Z]{3}\d{5})""").find(texto)?.groupValues?.get(1)
        val disciplina = Regex("""Disciplina:\s*(.+?)\s{2,}C[óo]digo""").find(texto)?.groupValues?.get(1)?.trim()
            ?: Regex("""(?m)^Disciplina:\s*([^\n]+?)\s+C[óo]digo""").find(texto)?.groupValues?.get(1)?.trim()
        val ini = INICIO_SECAO.find(texto)
        val trecho = if (ini == null) "" else texto.substring(ini.range.last + 1).let { r -> FIM_SECAO.find(r)?.let { r.substring(0, it.range.first) } ?: r }.trim()

        val media = Regex("""(?i)(?:\bMP\b|m[ée]dia(?:\s+parcial)?)\s*(?:\([A-Z]+\))?\s*(?:>=|≥|maior\s+ou\s+igual\s+(?:a|que))\s*(\d{1,2}(?:[,.]\d+)?)""")
            .find(trecho)?.groupValues?.get(1)?.let { BigDecimal(it.replace(',', '.')) }?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal.TEN }

        val (avaliacoes, origem) = porFormulas(trecho)?.let { it to "fórmula do plano" }
            ?: porPorcentagem(trecho)?.let { it to "porcentagens do plano" }
            ?: porPeso(trecho)?.let { it to "pesos do plano" }
            ?: (emptyList<AvaliacaoLida>() to "não encontrado")
        return Resultado(codigo, disciplina, avaliacoes, media, origem, trecho, extras(texto, trecho, avaliacoes.map { it.nome }), datas(texto, avaliacoes.map { it.nome }, hoje))
    }

    private val DATA = Regex("""(?<![\d/])(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?(?![\d/])""")

    /**
     * Datas das avaliações no cronograma: linha que cita o nome da avaliação (palavra inteira) e traz uma data só.
     * Vale a primeira linha achada. Sem ano na data: o deste ano, ou o próximo se a data já passou há mais de 60 dias
     * (plano do semestre seguinte importado nas férias). Linhas da data de aprovação do plano são ignoradas.
     */
    fun datas(texto: String, nomes: List<String>, hoje: java.time.LocalDate): Map<String, java.time.LocalDate> {
        val linhas = texto.lines().filterNot { Regex("""(?i)aprova[çc][ãa]o\s*\(""").containsMatchIn(it) || Regex("""(?i)data de aprova""").containsMatchIn(it) }
        return nomes.mapNotNull { nome ->
            val alvo = Regex("""(?i)(?<![\p{L}\d])${Regex.escape(nome)}(?![\p{L}\d])""")
            linhas.firstNotNullOfOrNull { l ->
                if (!alvo.containsMatchIn(l)) return@firstNotNullOfOrNull null
                val ds = DATA.findAll(l).toList()
                val m = ds.singleOrNull() ?: return@firstNotNullOfOrNull null
                val dia = m.groupValues[1].toInt(); val mes = m.groupValues[2].toInt()
                val ano = m.groupValues[3].ifEmpty { null }?.toInt()?.let { if (it < 100) 2000 + it else it }
                runCatching {
                    if (ano != null) java.time.LocalDate.of(ano, mes, dia)
                    else java.time.LocalDate.of(hoje.year, mes, dia).let { if (it < hoje.minusDays(60)) it.plusYears(1) else it }
                }.getOrNull()
            }?.let { nome to it }
        }.toMap()
    }

    private fun secao(texto: String, inicio: Regex, fim: Regex): String? {
        val i = inicio.find(texto) ?: return null
        val resto = texto.substring(i.range.last + 1)
        return (fim.find(resto)?.let { resto.substring(0, it.range.first) } ?: resto).trim().ifBlank { null }
    }

    private fun extras(texto: String, trecho: String, nomes: List<String>): Extras {
        val professor = Regex("""DOCENTE PRINCIPAL\s*:\s*(.+?)(?:\s{2,}|\s+Matr[íi]cula|$)""", RegexOption.MULTILINE).find(texto)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotBlank() && !it.startsWith("(") }
            ?.lowercase()?.split(" ")?.joinToString(" ") { w -> if (w in setOf("da", "de", "do", "das", "dos", "e")) w else w.replaceFirstChar(Char::titlecase) }
        val turma = Regex("""Turma:\s*([^\n]+?)\s*$""", RegexOption.MULTILINE).find(texto)?.groupValues?.get(1)?.trim()?.ifBlank { null }
        val creditos = Regex("""Cr[ée]ditos:\s*(\d+)""").find(texto)?.groupValues?.get(1)?.toInt()
        val ch = Regex("""Carga Hor[áa]ria Semestral:\s*(\d+)""").find(texto)?.groupValues?.get(1)?.toInt()
        val dist = Regex("""Te[óo]rica\s+Exerc[íi]cio\s+Laborat[óo]rio[\s\S]{0,60}?(\d+)\s+(\d+)\s+(\d+)""").find(texto)
            ?.groupValues?.let { Triple(it[1].toInt(), it[2].toInt(), it[3].toInt()) }
        val pre = secao(texto, Regex("""Pr[ée]-requisito:"""), Regex("""Distribui[çc][ãa]o da Carga|Cr[ée]ditos:"""))
            ?.let { Regex("""Disciplina:\s*([A-Z]{3}\d{5})\s*-\s*([^\n]+?)\s*$""", RegexOption.MULTILINE).findAll(it).map { m -> "${m.groupValues[1]} · ${m.groupValues[2].trim()}" }.toList() }
            .orEmpty()
        val conteudo = secao(texto, Regex("""(?i)Conte[úu]do Program[áa]tico:"""), Regex("""(?im)^\s*(Metodologia|Crit[ée]rios|Bibliografia)"""))
        val topicos = conteudo?.let { c ->
            Regex("""(?m)^\s*(\d+)\s*[.)-]\s*(.+?)\s*(?:\((\d+)\s*h(?:oras?)?\))?\s*:?\s*$""").findAll(c)
                .map { m -> "${m.groupValues[1]}. ${m.groupValues[2].trim().trimEnd(':')}" to m.groupValues[3].toIntOrNull() }.toList()
        }.orEmpty()
        val formulaFinal = Regex("""(?im)^\s*(M[ée]dia final\s*=\s*[^\n]+)$""").find(trecho)?.groupValues?.get(1)?.trim()?.replace(Regex("""\s+"""), " ")
        val extrasPontos = trecho.replace(Regex("""\s*\n\s*"""), " ").split(Regex("""(?<=[.!])\s+"""))
            .firstOrNull { Regex("""(?i)(ponto|pontua[çc][ãa]o)s?\s+extra|extra\s+[àa]quela""").containsMatchIn(it) }?.trim()
        val assuntos = mutableMapOf<String, String>()
        var atual: String? = null
        for (linha in trecho.lines()) {
            val m = Regex("""^\s*([A-Za-z]{1,4}\d{0,2})\s*:\s*(.+)$""").find(linha)
            val nome = m?.groupValues?.get(1)?.uppercase()
            when {
                nome != null && nome in nomes -> { atual = nome; assuntos[nome] = m.groupValues[2].trim() }
                atual != null && linha.isNotBlank() && !linha.contains("=") && linha.trim().first().isLowerCase() ->
                    assuntos[atual!!] = assuntos.getValue(atual!!) + " " + linha.trim()
                else -> atual = null
            }
        }
        val bibliografia = secao(texto, Regex("""(?i)Bibliografia b[áa]sica:"""), Regex("""(?im)^\s*(Bibliografia complementar|Cronograma|Observa[çc][ãa]o)"""))
            ?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.joinToString("\n")
        return Extras(professor, turma, creditos, ch, dist, pre, topicos, formulaFinal, extrasPontos, assuntos, bibliografia)
    }

    fun tipoDe(nome: String): TipoAvaliacao {
        val n = nome.uppercase()
        return when {
            n.startsWith("PF") || n.startsWith("EF") -> TipoAvaliacao.PROVA_FINAL
            n.startsWith("PS") || n.startsWith("SUB") -> TipoAvaliacao.SUBSTITUTIVA
            n.startsWith("TR") || n.startsWith("PROJ") -> TipoAvaliacao.TRABALHO
            n.startsWith("L") && !n.startsWith("LAB") -> TipoAvaliacao.LISTA
            n.startsWith("LAB") || n.startsWith("R") || n.startsWith("EX") -> TipoAvaliacao.PRATICA
            n.startsWith("SEM") -> TipoAvaliacao.SEMINARIO
            n.startsWith("P") || n.startsWith("T") || n.startsWith("AV") || n.startsWith("A") -> TipoAvaliacao.PROVA
            else -> TipoAvaliacao.OUTRA
        }
    }

    // ---------- 1. Fórmulas ----------

    /** Combinação linear: variável -> coeficiente. */
    private class Linear(val termos: Map<String, BigDecimal>, val constante: BigDecimal) {
        operator fun plus(o: Linear) = Linear(soma(termos, o.termos, BigDecimal.ONE), constante + o.constante)
        operator fun minus(o: Linear) = Linear(soma(termos, o.termos, BigDecimal.ONE.negate()), constante - o.constante)
        fun vezes(k: BigDecimal) = Linear(termos.mapValues { it.value.multiply(k, MC) }, constante.multiply(k, MC))
        val ehConstante get() = termos.isEmpty()
        companion object {
            fun soma(a: Map<String, BigDecimal>, b: Map<String, BigDecimal>, s: BigDecimal) =
                (a.keys + b.keys).associateWith { (a[it] ?: BigDecimal.ZERO) + (b[it] ?: BigDecimal.ZERO).multiply(s) }
            fun num(v: BigDecimal) = Linear(emptyMap(), v)
            fun variavel(n: String) = Linear(mapOf(n to BigDecimal.ONE), BigDecimal.ZERO)
        }
    }

    private class Analisador(texto: String) {
        private val tokens = Regex("""\d+(?:[,.]\d+)?%?|[A-Za-zÀ-ú][A-Za-zÀ-ú0-9_]*|[-+*/×().]""").findAll(texto).map { it.value }.toList()
        private var i = 0
        private fun ver() = tokens.getOrNull(i)

        fun expressao(): Linear {
            var v = termo()
            while (ver() == "+" || ver() == "-") v = if (tokens[i++] == "+") v + termo() else v - termo()
            return v
        }

        private fun termo(): Linear {
            var v = fator()
            while (true) {
                val t = ver() ?: break
                v = when {
                    t == "*" || t == "×" || t == "." -> { i++; mult(v, fator()) }
                    t == "/" -> { i++; val d = fator(); require(d.ehConstante && d.constante.signum() != 0); v.vezes(BigDecimal.ONE.divide(d.constante, MC)) }
                    t == "(" || t[0].isLetterOrDigit() -> mult(v, fator()) // multiplicação implícita: "0,3 TE1"
                    else -> break
                }
            }
            return v
        }

        private fun mult(a: Linear, b: Linear): Linear {
            require(a.ehConstante || b.ehConstante)
            return if (a.ehConstante) b.vezes(a.constante) else a.vezes(b.constante)
        }

        private fun fator(): Linear {
            val t = ver() ?: throw IllegalArgumentException()
            i++
            return when {
                t == "(" -> expressao().also { require(ver() == ")"); i++ }
                t == "-" -> fator().vezes(BigDecimal.ONE.negate())
                t[0].isDigit() -> {
                    val pct = t.endsWith("%")
                    val v = BigDecimal(t.removeSuffix("%").replace(',', '.'))
                    Linear.num(if (pct) v.divide(BigDecimal(100), MC) else v)
                }
                t[0].isLetter() -> Linear.variavel(t.uppercase())
                else -> throw IllegalArgumentException()
            }
        }

        fun terminou() = i == tokens.size
    }

    private fun porFormulas(trecho: String): List<AvaliacaoLida>? {
        val defs = mutableMapOf<String, Linear>()
        for (linha in trecho.lines()) {
            val m = Regex("""^\s*(?:[-•]\s*)?([A-Za-z][A-Za-z0-9_]{0,9})\s*=\s*(.+)$""").find(linha) ?: continue
            val nome = m.groupValues[1].uppercase()
            val expr = m.groupValues[2].substringBefore(" onde").trim()
            val lin = runCatching { Analisador(expr).let { a -> a.expressao().also { require(a.terminou()) } } }.getOrNull() ?: continue
            if (lin.ehConstante) continue
            defs[nome] = lin
        }
        if (defs.isEmpty()) return null
        // Alvo: a média parcial; a definição que não é usada por outra e não envolve prova final.
        val usadas = defs.values.flatMap { it.termos.keys }.toSet()
        val candidatos = defs.keys.filter { it !in usadas && it !in FINAIS && defs.getValue(it).termos.keys.none { v -> v in FINAIS } }
        val alvo = listOf("MP", "MEDIA", "M", "MS", "NP", "NF", "MF").firstOrNull { it in candidatos } ?: candidatos.singleOrNull() ?: return null

        fun expandir(l: Linear, profundidade: Int = 0): Linear {
            require(profundidade < 10)
            return l.termos.entries.fold(Linear.num(l.constante)) { acc, (v, k) ->
                acc + (defs[v]?.let { expandir(it, profundidade + 1) } ?: Linear.variavel(v)).vezes(k)
            }
        }
        val final = runCatching { expandir(defs.getValue(alvo)) }.getOrNull() ?: return null
        val pesos = final.termos.filter { it.value.signum() > 0 }
        if (pesos.size < 1 || pesos.size != final.termos.size) return null
        return pesos.entries.sortedBy { primeiraVez(trecho, it.key) }
            .map { (n, k) -> AvaliacaoLida(n, k.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros(), tipoDe(n)) }
    }

    /** Ordem em que a avaliação aparece no plano (TE1, P1, TE2, P2...). */
    private fun primeiraVez(texto: String, nome: String) =
        Regex("""\b${Regex.escape(nome)}\b""", RegexOption.IGNORE_CASE).find(texto)?.range?.first ?: Int.MAX_VALUE

    // ---------- 2. Porcentagens ----------

    private fun porPorcentagem(trecho: String): List<AvaliacaoLida>? {
        val achados = linkedMapOf<String, BigDecimal>()
        Regex("""\b([A-Z]{1,4}\d{0,2})\b[^%\n=]{0,30}?(\d{1,3}(?:[,.]\d+)?)\s*%""").findAll(trecho).forEach { m ->
            achados.putIfAbsent(m.groupValues[1], BigDecimal(m.groupValues[2].replace(',', '.')))
        }
        val soma = achados.values.fold(BigDecimal.ZERO, BigDecimal::add)
        if (achados.size < 2 || soma.compareTo(BigDecimal(100)) != 0) return null
        return achados.map { (n, p) -> AvaliacaoLida(n, p.divide(BigDecimal(100), MC).stripTrailingZeros(), tipoDe(n)) }
    }

    // ---------- 3. "peso N" ----------

    private fun porPeso(trecho: String): List<AvaliacaoLida>? {
        val achados = linkedMapOf<String, BigDecimal>()
        Regex("""\b([A-Z]{1,4}\d{0,2})\b[^\n]{0,20}?\b[Pp]eso\s*(\d+(?:[,.]\d+)?)""").findAll(trecho).forEach { m ->
            achados.putIfAbsent(m.groupValues[1], BigDecimal(m.groupValues[2].replace(',', '.')))
        }
        if (achados.size < 2) return null
        return achados.map { (n, p) -> AvaliacaoLida(n, p, tipoDe(n)) }
    }
}
