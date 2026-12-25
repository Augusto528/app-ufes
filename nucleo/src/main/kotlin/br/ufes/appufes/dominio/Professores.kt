package br.ufes.appufes.dominio

import java.text.Collator
import java.util.Locale

/** Regras da aba Professores: ordem, departamento, e-mails e os professores que o app já conhece pelas matérias. */
object Professores {
    /** Nome do departamento pelo começo do código da matéria, como no PPC 2022 de Engenharia Elétrica (prograd.ufes.br, ppc_engenharia_eletrica.pdf). */
    private val DEPARTAMENTOS = mapOf(
        "ELE" to "Engenharia Elétrica", "MAT" to "Matemática", "FIS" to "Física", "QUI" to "Química", "INF" to "Informática",
        "STA" to "Estatística", "EPR" to "Engenharia de Produção", "HID" to "Engenharia Ambiental", "LET" to "Linguagens, Cultura e Educação",
    )
    val departamentos: List<String> = DEPARTAMENTOS.values.sorted()

    fun departamentoDoCodigo(codigo: String?): String? = DEPARTAMENTOS[codigo.orEmpty().trim().take(3).uppercase()]

    /** Um professor salvo, só com o que a ordem e a busca usam. [codigos]: os das matérias dele. */
    data class Ficha(val id: Long, val nome: String, val departamento: String, val materias: List<String>, val codigos: List<String?>, val doSemestre: Boolean) {
        /** O que você escreveu ou, sem isso, o da maioria das matérias dele. */
        val departamentoEfetivo: String? get() = departamento.trim().ifEmpty { null }
            ?: codigos.mapNotNull(::departamentoDoCodigo).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    enum class Ordem(val rotulo: String) {
        SEMESTRE("Semestre"), NOME("A–Z"), DEPARTAMENTO("Departamento"), MATERIA("Matéria");

        companion object { fun de(nome: String?) = entries.firstOrNull { it.name == nome } ?: SEMESTRE }
    }

    /** [titulo] nulo: lista única, sem divisão. */
    data class Grupo(val titulo: String?, val ids: List<Long>)

    /** Sempre em ordem alfabética dentro do grupo. Por matéria, quem dá mais de uma aparece em cada uma; sem departamento ou matéria vai para o fim. */
    fun agrupar(fichas: List<Ficha>, ordem: Ordem, semestre: String?): List<Grupo> {
        val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"))
        val l = fichas.sortedWith(compareBy(collator) { semTitulo(it.nome) })
        fun porTitulo(pares: List<Pair<String?, Long>>, fim: String): List<Grupo> {
            val nomes = mutableMapOf<String, String>()
            val grupos = pares.groupBy({ (t, _) -> t?.let { CatalogoCurso.chave(it).also { k -> nomes.getOrPut(k) { t } } } }, { it.second })
            return grupos.entries.filter { it.key != null }.map { Grupo(nomes.getValue(it.key!!), it.value.distinct()) }.sortedWith(compareBy(collator) { it.titulo!! }) +
                listOfNotNull(grupos[null]?.let { Grupo(fim, it) })
        }
        return when (ordem) {
            Ordem.NOME -> listOf(Grupo(null, l.map { it.id }))
            Ordem.DEPARTAMENTO -> porTitulo(l.map { it.departamentoEfetivo to it.id }, "Sem departamento")
            Ordem.MATERIA -> porTitulo(l.flatMap { f -> f.materias.ifEmpty { listOf(null) }.map { it to f.id } }, "Sem matéria")
            Ordem.SEMESTRE -> {
                val (deste, outros) = l.partition { it.doSemestre }
                listOf(Grupo("Deste semestre" + semestre?.let { " ($it)" }.orEmpty(), deste.map { it.id }), Grupo(if (deste.isEmpty()) null else "Outros professores", outros.map { it.id }))
            }
        }.filter { it.ids.isNotEmpty() }
    }

    private val TITULO = Regex("""^((prof(essora?|a)?|dra?)\b\.?ª?\s*)+""", RegexOption.IGNORE_CASE)
    private fun semTitulo(nome: String) = nome.trim().replace(TITULO, "").ifBlank { nome.trim() }

    /** Primeira letra do primeiro e do último nome, sem contar "Prof." e "Dra.". */
    fun iniciais(nome: String): String {
        val p = semTitulo(nome).split(Regex("\\s+")).filter { it.isNotEmpty() }
        return (p.firstOrNull()?.take(1).orEmpty() + (if (p.size > 1) p.last().take(1) else "")).uppercase().ifEmpty { "?" }
    }

    fun emailValido(e: String) = Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""").matches(e.trim())

    /** "maria.silva@ufes.br" vira "Maria Silva"; com número ou uma palavra só não dá para saber. */
    fun nomeDoEmail(email: String): String {
        val antes = email.substringBefore('@')
        val p = antes.split('.', '_', '-').filter { it.length > 1 }
        return if (antes.any(Char::isDigit) || p.size < 2) "" else p.joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }
    }

    /** "MARIA DA SILVA" (como vem nos PDFs da UFES) vira "Maria da Silva". Nome já com minúsculas fica como está. */
    fun nomeLegivel(nome: String): String {
        val n = nome.trim().replace(Regex("\\s+"), " ")
        if (n.any(Char::isLowerCase)) return n
        return n.lowercase().split(' ').joinToString(" ") { if (it in setOf("da", "de", "do", "das", "dos", "e")) it else it.replaceFirstChar(Char::uppercase) }
    }

    /** Alguém citado numa matéria ou numa turma escolhida. */
    data class Citado(val nome: String, val email: String, val materia: String)
    data class Sugestao(val nome: String, val email: String, val materias: List<String>) {
        /** O que mostrar: o nome ou, sem ele, o que dá para tirar do e-mail. */
        val rotulo: String get() = nome.ifEmpty { nomeDoEmail(email).ifEmpty { email } }
    }

    /** Junta os citados que são a mesma pessoa (mesmo e-mail ou mesmo nome) e tira quem já foi salvo ou ignorado. */
    fun sugestoes(citados: List<Citado>, nomesSalvos: Collection<String>, emailsSalvos: Collection<String>): List<Sugestao> {
        val nomes = nomesSalvos.map(CatalogoCurso::chave).filter { it.isNotEmpty() }.toSet()
        val emails = emailsSalvos.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val l = mutableListOf<Sugestao>()
        for (c in citados) {
            val email = c.email.trim().takeIf(::emailValido).orEmpty()
            val nome = nomeLegivel(c.nome).takeUnless { it.length < 4 || "definid" in CatalogoCurso.chave(it) }.orEmpty() // "PROFESSOR NÃO DEFINIDO" da oferta
            if (email.isEmpty() && nome.isEmpty()) continue
            val i = l.indexOfFirst { (email.isNotEmpty() && it.email.equals(email, true)) || (nome.isNotEmpty() && CatalogoCurso.chave(it.nome) == CatalogoCurso.chave(nome)) }
            if (i < 0) l += Sugestao(nome, email, listOf(c.materia))
            else l[i] = l[i].let { s ->
                s.copy(nome = s.nome.ifEmpty { nome }, email = s.email.ifEmpty { email }, materias = if (s.materias.any { mesmaMateria(it, c.materia) }) s.materias else s.materias + c.materia)
            }
        }
        return l.filter { CatalogoCurso.chave(it.nome) !in nomes && it.email.lowercase() !in emails }
    }

    fun mesmaMateria(a: String, b: String) = CatalogoCurso.chave(a) == CatalogoCurso.chave(b)
}
