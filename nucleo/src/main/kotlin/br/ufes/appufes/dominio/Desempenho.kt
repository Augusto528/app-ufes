package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.RoundingMode

/** Aproveitamento por tipo de avaliação: nota / nota máxima, só das avaliações já corrigidas. */
object Desempenho {
    data class Nota(val tipo: TipoAvaliacao, val nota: BigDecimal, val maxima: BigDecimal)
    data class PorTipo(val tipo: TipoAvaliacao, val quantidade: Int, val percentual: BigDecimal)

    fun porTipo(notas: List<Nota>): List<PorTipo> =
        notas.filter { it.maxima > BigDecimal.ZERO }.groupBy { it.tipo }.map { (tipo, l) ->
            val pct = l.fold(BigDecimal.ZERO) { s, n -> s + n.nota } * BigDecimal(100)
            PorTipo(tipo, l.size, pct.divide(l.fold(BigDecimal.ZERO) { s, n -> s + n.maxima }, 1, RoundingMode.HALF_UP))
        }.sortedByDescending { it.percentual }
}
