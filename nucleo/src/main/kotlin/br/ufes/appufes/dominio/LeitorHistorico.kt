package br.ufes.appufes.dominio

import java.math.BigDecimal

/**
 * Lê o texto do PDF "Histórico Acadêmico" do Portal do Aluno da UFES.
 * O importador põe um TAB antes das palavras da metade direita da página (estrutura e docente): assim a segunda
 * linha do nome da matéria ("ELÉTRICA") não se mistura com o sobrenome do professor que fica na mesma linha.
 */
object LeitorHistorico {
    data class Linha(
        val semestre: String, val codigo: String, val nome: String, val creditos: Int, val cargaHoraria: Int,
        /** Nula quando o histórico não traz média (ex.: matriculado, trancado, reprovado por frequência). */
        val media: BigDecimal?,
        /** Sigla da UFES: AP, RN, RF, MT, DI, AE... */
        val situacao: String,
    )

    data class Resultado(val linhas: List<Linha>, val crOficial: BigDecimal?)

    /** Legenda do próprio histórico. */
    val SITUACOES = mapOf(
        "AD" to "Adiantamento", "AE" to "Aproveitamento", "AL" to "Amparo Legal", "AP" to "Aprovado",
        "ASC" to "Disciplina sem Oferta", "CA" to "Cancelado", "CAN" to "Disciplina Interrompida", "DI" to "Dispensa",
        "IF" to "Infrequente", "IN" to "Incompleto", "MT" to "Matrícula", "RF" to "Reprovado por Freqüência",
        "RN" to "Reprovado por Nota", "TR" to "Trancamento de Curso",
    )

    private val semestre = Regex("""^(\d{4}/[12])$""")
    private val linha = Regex("""^([A-Z]{3}\d{5})\s+(.+?)\s+(\d{1,2})\s+(\d{1,3})\s+(?:(\d{1,2},\d{1,3})\s+)?([A-Z]{2,3})(?:\s|$)""")
    private val continuacao = Regex("""^[A-ZÀ-Ý0-9 ,.()\-–/]*[A-ZÀ-Ý][A-ZÀ-Ý0-9 ,.()\-–/]*$""")
    private val cr = Regex("""Coeficiente de Rendimento Acumulado:\s*(\d+[.,]\d+)""")

    fun ler(texto: String): Resultado {
        val linhas = mutableListOf<Linha>()
        var atual: String? = null
        var aberta: Int? = null // índice da última linha cujo nome ainda pode continuar
        for (bruta in texto.lines()) {
            val inteira = bruta.replace('\t', ' ').trim().replace(Regex("""\s+"""), " ")
            val esquerda = bruta.substringBefore('\t').trim()
            semestre.find(inteira)?.let { atual = it.groupValues[1]; aberta = null; continue }
            val m = linha.find(inteira)
            if (m != null && atual != null && m.groupValues[6] in SITUACOES) {
                val (cod, nome, cred, ch, media, sit) = m.destructured
                linhas += Linha(atual!!, cod, nome, cred.toInt(), ch.toInt(), media.takeIf { it.isNotEmpty() }?.let { BigDecimal(it.replace(',', '.')) }, sit)
                aberta = linhas.lastIndex
                continue
            }
            val i = aberta
            if (i != null && esquerda.isNotEmpty() && continuacao.matches(esquerda)) {
                linhas[i] = linhas[i].copy(nome = linhas[i].nome + " " + esquerda)
            } else if (inteira.isNotEmpty() && esquerda.isNotEmpty()) {
                aberta = null // cabeçalho, rodapé ou outra coisa: o nome acabou
            }
        }
        val crOficial = cr.find(texto.replace('\t', ' '))?.groupValues?.get(1)?.replace(',', '.')?.let(::BigDecimal)
        return Resultado(linhas, crOficial)
    }

    private val minusculas = setOf("a", "à", "ao", "as", "às", "com", "da", "das", "de", "do", "dos", "e", "em", "na", "no", "o", "os", "ou", "para", "por")
    private val romanos = Regex("""^(I|II|III|IV|V|VI|VII|VIII|IX|X)$""")

    /** "CÁLCULO II" → "Cálculo II", para matérias que não estão na matriz do app. */
    fun nomeLegivel(nome: String): String = nome.split(' ').filter { it.isNotEmpty() }.mapIndexed { i, p ->
        val min = p.lowercase()
        when {
            romanos.matches(p) -> p
            i > 0 && min in minusculas -> min
            else -> min.replaceFirstChar { it.uppercase() }
        }
    }.joinToString(" ")
}
