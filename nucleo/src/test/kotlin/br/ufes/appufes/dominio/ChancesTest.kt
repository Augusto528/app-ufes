package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ChancesTest {
    private fun r(situacao: Situacao, necessaria: String?, media: String? = "6", final: String? = null) = ResultadoNotas(
        mediaParcial = media?.let(::BigDecimal), pontuacaoAcumulada = BigDecimal.ZERO, maximoPossivel = BigDecimal.TEN, pendentes = 1,
        necessariaNasRestantes = necessaria?.let(::BigDecimal), mediaProjetada = null, situacao = situacao, mediaSemestre = null,
        notaNecessariaNaFinal = final?.let(::BigDecimal), notaFinal = null,
    )

    @Test fun faixasDoAugusto() {
        assertEquals(Chance.QUASE_GARANTIDO, Chance.de(r(Situacao.EM_ANDAMENTO, "2.99")))
        assertEquals(Chance.ALTA, Chance.de(r(Situacao.EM_ANDAMENTO, "3")))
        assertEquals(Chance.ALTA, Chance.de(r(Situacao.EM_ANDAMENTO, "4.99")))
        assertEquals(Chance.BAIXA, Chance.de(r(Situacao.EM_ANDAMENTO, "5")))
        assertEquals(Chance.BAIXA, Chance.de(r(Situacao.EM_ANDAMENTO, "11")))
        assertEquals(Chance.SEM_NOTAS, Chance.de(r(Situacao.EM_ANDAMENTO, "7", media = null)))
        assertEquals(Chance.ALTA, Chance.de(r(Situacao.EM_PROVA_FINAL, null, final = "4.5")))
        assertEquals(Chance.APROVADO, Chance.de(r(Situacao.APROVADO, null)))
        assertEquals(true, Chance.ALTA.provavel)
        assertEquals(false, Chance.BAIXA.provavel)
    }
}
