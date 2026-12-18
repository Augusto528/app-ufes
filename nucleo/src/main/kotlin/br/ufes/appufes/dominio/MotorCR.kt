package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * CR (coeficiente de rendimento) da UFES: Σ(nota × créditos) / Σ créditos das disciplinas cursadas com resultado.
 * Cada tentativa entra com sua própria nota e créditos (disciplina refeita conta as duas vezes, decisão do Augusto).
 */
object MotorCR {
    data class Tentativa(val nota: BigDecimal, val creditos: Int)

    fun calcular(tentativas: List<Tentativa>): BigDecimal? {
        val creditos = tentativas.sumOf { it.creditos }
        if (creditos == 0) return null
        return tentativas.fold(BigDecimal.ZERO) { s, t -> s + t.nota * BigDecimal(t.creditos) }
            .divide(BigDecimal(creditos), 10, RoundingMode.HALF_UP)
    }

    /**
     * Meta de CR: média mínima nos próximos [creditos] para o CR chegar a [meta].
     * Pode dar acima de 10 (meta inalcançável) ou abaixo de 0 (já garantida). Arredonda para cima, 2 casas.
     */
    fun mediaParaMeta(tentativas: List<Tentativa>, meta: BigDecimal, creditos: Int): BigDecimal? {
        if (creditos <= 0) return null
        val soma = tentativas.fold(BigDecimal.ZERO) { s, t -> s + t.nota * BigDecimal(t.creditos) }
        val total = tentativas.sumOf { it.creditos } + creditos
        return (meta * BigDecimal(total) - soma).divide(BigDecimal(creditos), 2, RoundingMode.UP)
    }
}
