package br.ufes.appufes.dominio

import java.time.LocalDate

object Datas {
    /**
     * Lê dd/mm/aaaa sem exigir a barra: aceita "14/9/2026", "14-09-26", "14.09.2026" e só números ("14092026"),
     * porque o teclado numérico de muitos celulares não tem "/". Ano com 2 dígitos = 20xx. Nulo se a data não existe.
     */
    fun ler(texto: String): LocalDate? {
        val t = texto.trim()
        val partes = if (t.all(Char::isDigit)) when (t.length) {
            8 -> listOf(t.substring(0, 2), t.substring(2, 4), t.substring(4))
            6 -> listOf(t.substring(0, 2), t.substring(2, 4), t.substring(4))
            else -> return null
        } else t.split(Regex("""[/\-. ]+"""))
        if (partes.size != 3 || partes.any { p -> p.isEmpty() || !p.all(Char::isDigit) }) return null
        val (d, m, a) = partes.map { it.toInt() }
        val ano = when (partes[2].length) { 2 -> 2000 + a; 4 -> a; else -> return null }
        return runCatching { LocalDate.of(ano, m, d) }.getOrNull()
    }
}
