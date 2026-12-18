package br.ufes.appufes.dominio

import java.math.BigDecimal

/**
 * Procura notas em e-mails de professores. Só sugere: nada é gravado sem você conferir na prévia.
 * Acha a matéria pelo nome (ou código) no assunto/corpo e a nota na linha que tem a sua matrícula ou o seu nome;
 * sem isso, numa linha que fala em "nota". A avaliação é a pendente citada pelo nome (P1 = Prova 1), ou a única pendente.
 */
object LeitorEmailNotas {
    data class Pendente(val id: Long, val nome: String, val valor: BigDecimal = BigDecimal.TEN)
    data class Materia(val id: Long, val nome: String, val codigo: String, val pendentes: List<Pendente>)
    data class Email(val id: String, val de: String, val assunto: String, val corpo: String)

    data class Sugestao(
        val email: Email, val materiaId: Long, val avaliacaoId: Long?, val nota: BigDecimal?,
        /** Linha de onde a nota saiu, para você conferir. */
        val trecho: String,
        /** true quando a linha tem a sua matrícula ou o seu nome, ou o e-mail é do Google Sala de Aula (sempre seu). */
        val identificado: Boolean,
        /** Nome do trabalho no Sala de Aula; serve para criar a avaliação quando ela não existe. */
        val titulo: String? = null,
        /** Valor máximo quando a nota vem como "4/5"; nulo = escala de 0 a 10 ou a da avaliação. */
        val notaMaxima: BigDecimal? = null,
    )

    // Fora de horas ("4:23 PM"), datas, porcentagens e números maiores.
    private val numero = Regex("""(?<![\d.,/:])(10(?:[.,]0{1,2})?|\d(?:[.,]\d{1,2})?)(?![\d,/:]|[.]\d|\s*%|\s*(?:h|am|pm)\b)""", RegexOption.IGNORE_CASE)
    private val fracao = Regex("""(?<![\d.,/:])(\d{1,3}(?:[.,]\d{1,2})?)\s*/\s*(\d{1,3})(?![\d/])""")
    private val tituloSalaDeAula = Regex("""["“]([^"”]+)["”]""")

    fun analisar(email: Email, materias: List<Materia>, matricula: String, nome: String): Sugestao? {
        val tudo = chave(email.assunto + "\n" + email.corpo)
        if ("classroom.google.com" in email.de.lowercase()) return salaDeAula(email, materias, tudo)
        val materia = materias.filter { it.pendentes.isNotEmpty() }.firstOrNull { m ->
            chave(m.nome).let { it.isNotEmpty() && " $it " in " $tudo " } || (m.codigo.isNotBlank() && m.codigo.lowercase() in tudo)
        } ?: return null

        val linhas = email.corpo.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val mat = matricula.filter(Char::isDigit)
        val nomeChave = chave(nome)
        val minha = linhas.firstOrNull { l -> (mat.length >= 6 && mat in l.filter(Char::isDigit)) || (nomeChave.length >= 8 && nomeChave in chave(l)) }
        val linha = minha ?: linhas.firstOrNull { "nota" in chave(it) && numero.containsMatchIn(semMatricula(it, mat)) } ?: return null
        val nota = numero.findAll(semMatricula(linha, mat)).lastOrNull()?.value?.replace(',', '.')?.let(::BigDecimal)

        val textoAv = chave(email.assunto + " " + linha)
        val av = materia.pendentes.firstOrNull { p -> apelidos(p.nome).any { a -> " $a " in " $textoAv " } }
            ?: materia.pendentes.singleOrNull()
        return Sugestao(email, materia.id, av?.id, nota, linha, minha != null)
    }

    /** Google Sala de Aula: o e-mail é só seu, o trabalho vem no assunto entre aspas e a nota como "4/5". */
    private fun salaDeAula(email: Email, materias: List<Materia>, tudo: String): Sugestao? {
        val materia = materias.firstOrNull { m -> chave(m.nome).let { it.isNotEmpty() && " $it " in " $tudo " } } ?: return null
        val titulo = tituloSalaDeAula.find(email.assunto)?.groupValues?.get(1)?.trim()?.trimEnd('…', '.')?.trim()
        val linhas = email.corpo.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val (linha, f) = linhas.firstNotNullOfOrNull { l -> fracao.find(l)?.let { l to it } } ?: (linhas.firstOrNull().orEmpty() to null)
        val nota = f?.groupValues?.get(1)?.replace(',', '.')?.let(::BigDecimal)
        val max = f?.groupValues?.get(2)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }
        val ok = nota != null && max != null && nota <= max.multiply(BigDecimal("1.5"))
        val av = titulo?.let { t -> materia.pendentes.firstOrNull { p -> chave(t).let { k -> k == chave(p.nome) || (k.length >= 6 && k in chave(p.nome)) || (chave(p.nome).length >= 6 && chave(p.nome) in k) } } }
        return Sugestao(email, materia.id, av?.id, if (ok) nota else null, linha, true, titulo, if (ok) max else null)
    }

    private fun semMatricula(l: String, mat: String) = if (mat.length >= 6) l.replace(Regex(mat.toCharArray().joinToString("""[.\-\s]?""")), " ") else l

    /** "Prova 1" também aparece como "P1"; "Teste 2" como "T2". */
    fun apelidos(nome: String): List<String> {
        val k = chave(nome)
        val m = Regex("""^([a-z])[a-z]*\s*(\d+)$""").find(k) ?: return listOf(k)
        val (letra, n) = m.destructured
        return listOf(k, "$letra$n", "$letra $n")
    }

    fun chave(s: String) = CatalogoCurso.chave(s)
}
