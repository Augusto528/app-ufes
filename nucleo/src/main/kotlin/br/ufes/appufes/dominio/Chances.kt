package br.ufes.appufes.dominio

import java.math.BigDecimal

/**
 * Chance de passar numa matéria em curso, pela média que ainda falta tirar (escala 0 a 10).
 * Faixas definidas pelo Augusto: precisa de menos de 3 = quase garantido, menos de 5 = alta, 5 ou mais = baixa.
 */
enum class Chance(val rotulo: String) {
    APROVADO("Aprovado"), QUASE_GARANTIDO("Quase garantido"), ALTA("Chance alta"), BAIXA("Chance baixa"), SEM_NOTAS("Sem notas ainda"), REPROVADO("Reprovado");

    /** Conta como concluída ao montar o próximo semestre. */
    val provavel get() = this == APROVADO || this == QUASE_GARANTIDO || this == ALTA

    companion object {
        private val TRES = BigDecimal(3)
        private val CINCO = BigDecimal(5)

        fun de(r: ResultadoNotas): Chance = when (r.situacao) {
            Situacao.APROVADO, Situacao.APROVADO_NA_FINAL -> APROVADO
            Situacao.REPROVADO -> REPROVADO
            Situacao.SEM_NOTAS -> SEM_NOTAS
            // Na final, a nota necessária nela é o que falta.
            Situacao.EM_PROVA_FINAL -> faixa(r.notaNecessariaNaFinal)
            Situacao.EM_ANDAMENTO -> if (r.mediaParcial == null) SEM_NOTAS else faixa(r.necessariaNasRestantes)
        }

        private fun faixa(n: BigDecimal?): Chance = when {
            n == null -> SEM_NOTAS
            n < TRES -> QUASE_GARANTIDO
            n < CINCO -> ALTA
            else -> BAIXA
        }
    }
}
