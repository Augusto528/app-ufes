package br.ufes.appufes.ui.telas

import java.math.BigDecimal
import java.math.RoundingMode

/** Exibe com vírgula e até duas casas, sem alterar o valor guardado. */
fun formatarNota(n: BigDecimal): String =
    n.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().let { if (it.scale() < 1) it.setScale(1) else it }
        .toPlainString().replace('.', ',')

/** Lê "7,5" ou "7.5". Nulo se vazio; erro se fora de 0 a 10. */
fun lerNota(texto: String): Result<BigDecimal?> = runCatching {
    val t = texto.trim()
    if (t.isEmpty()) return@runCatching null
    val n = t.replace(',', '.').toBigDecimal()
    require(n >= BigDecimal.ZERO && n <= BigDecimal.TEN) { "A nota deve estar entre 0 e 10" }
    n
}

/** Lê decimal com vírgula ou ponto; nulo se vazio. */
fun lerDecimal(texto: String): Result<BigDecimal?> = runCatching {
    texto.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.toBigDecimal()
}

/** "1,2 de 3" (ou "4 de 10 · 1,2 de 3" se as pendentes valem pontos diferentes): o que precisa, na escala de cada avaliação. */
fun textoNecessaria(necessaria: BigDecimal, pendentes: List<br.ufes.appufes.dominio.ItemAvaliacao>): String =
    br.ufes.appufes.dominio.MotorNotas.naEscala(necessaria, pendentes).joinToString(" · ") { (n, max) -> "${formatarNota(n)} de ${formatarNota(max)}" }
        .ifEmpty { formatarNota(necessaria) }

/** Nome curto para a grade: "Circuitos Elétricos II" vira "Circ. Elét. II". */
fun abreviarNome(nome: String) = nome.split(' ').filter { it.length > 2 || it.uppercase() == it }
    .joinToString(" ") { if (it.length > 6 && it.uppercase() != it) it.take(4) + "." else it }
