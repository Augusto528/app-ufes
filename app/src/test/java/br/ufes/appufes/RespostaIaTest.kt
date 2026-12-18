package br.ufes.appufes

import br.ufes.appufes.data.RespostaIa
import br.ufes.appufes.dominio.LeitorPlano
import br.ufes.appufes.dominio.PromptPlano
import br.ufes.appufes.dominio.TipoAvaliacao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
class RespostaIaTest {
    @Test fun leRespostaComCercaDeCodigoECamposAusentes() {
        val r = RespostaIa.ler(
            """
            Aqui está:
            ```json
            {"codigo": "ELE12345", "disciplina": null, "mediaAprovacao": 6.7,
             "avaliacoes": [{"nome": "T1", "tipo": "TRABALHO", "peso": 0.4, "assunto": "Leis de Kirchhoff"},
                            {"nome": "P1", "tipo": "xyz", "peso": "0,6", "assunto": null}],
             "professor": null, "topicos": [{"titulo": "1. Circuitos", "horas": 10}], "bibliografia": null}
            ```
            """.trimIndent(),
        )
        assertEquals("ELE12345", r.codigo)
        assertEquals(null, r.disciplina)
        assertEquals(0, r.mediaAprovacao!!.compareTo(BigDecimal("6.7")))
        assertEquals(listOf("T1", "P1"), r.avaliacoes.map { it.nome })
        assertEquals(TipoAvaliacao.TRABALHO, r.avaliacoes[0].tipo)
        assertEquals(TipoAvaliacao.PROVA, r.avaliacoes[1].tipo) // tipo inválido: deduz do nome
        assertEquals(0, r.avaliacoes[1].peso.compareTo(BigDecimal("0.6")))
        assertEquals(mapOf("T1" to "Leis de Kirchhoff"), r.extras.assuntos)
        assertEquals(listOf("1. Circuitos" to 10), r.extras.topicos)
        assertEquals(null, r.extras.professor)
        assertEquals("resposta da IA (confira)", r.origem)
    }

    @Test fun pesosQueNaoSomamUmSaoSinalizados() {
        val r = RespostaIa.ler("""{"avaliacoes": [{"nome": "P1", "peso": 0.5}, {"nome": "P2", "peso": 0.3}]}""")
        assertTrue(r.origem.contains("0.8"))
    }

    @Test(expected = IllegalArgumentException::class) fun semJsonDaErroClaro() { RespostaIa.ler("não sei") }

    @Test(expected = IllegalArgumentException::class) fun pesoInvalidoNaoEntra() {
        RespostaIa.ler("""{"avaliacoes": [{"nome": "P1", "peso": 0}]}""")
    }

    @Test fun semAvaliacoesNaoInventa() {
        val r = RespostaIa.ler("{}")
        assertEquals(emptyList<Any>(), r.avaliacoes)
        assertEquals(LeitorPlano.Extras(), r.extras)
    }

    @Test fun promptLevaOTextoDoPlano() {
        assertTrue(PromptPlano.montar("MP = (P1+P2)/2").contains("MP = (P1+P2)/2"))
    }
}
