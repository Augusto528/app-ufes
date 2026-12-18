package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class LeitorPlanoTest {
    private fun pesos(r: LeitorPlano.Resultado) = r.avaliacoes.associate { it.nome to it.peso.stripTrailingZeros().toPlainString() }

    /** Plano de Ensino real de Algoritmos Numéricos 2026/2 (pdftotext), sem o nome da docente. */
    @Test fun planoDeAlgoritmosNumericos() {
        val r = LeitorPlano.ler(javaClass.getResource("/plano-ensino-algoritmos-numericos.txt")!!.readText())
        assertEquals("INF15939", r.codigo)
        assertEquals("ALGORITMOS NUMÉRICOS", r.disciplina)
        // MP = (N1+N2)/2, N1 = 0,3*TE1 + 0,7*P1, N2 = 0,3*TE2 + 0,7*P2
        assertEquals(mapOf("TE1" to "0.15", "P1" to "0.35", "TE2" to "0.15", "P2" to "0.35"), pesos(r))
        assertEquals(listOf("TE1", "TE2", "P1", "P2"), r.avaliacoes.map { it.nome }) // ordem em que aparecem no plano
        assertEquals(BigDecimal("6.7"), r.mediaAprovacao)
        assertEquals(TipoAvaliacao.PROVA, r.avaliacoes.first { it.nome == "P1" }.tipo)

        val e = r.extras
        assertEquals(null, e.professor) // nome removido do arquivo de teste
        assertEquals("06.1 N", e.turma)
        assertEquals(3, e.creditos)
        assertEquals(60, e.cargaHoraria)
        assertEquals(Triple(45, 0, 15), e.distribuicao)
        assertEquals(listOf("MAT15932 · ÁLGEBRA LINEAR", "MAT15937 · CÁLCULO IV", "INF15933 · PROGRAMAÇÃO ORIENTADA A OBJETOS"), e.preRequisitos)
        assertEquals(7, e.topicos.size)
        assertEquals("1. Computação numérica" to 6, e.topicos.first())
        assertEquals(60, e.topicos.sumOf { it.second ?: 0 })
        assertEquals("Média final = (MP + PF)/2", e.formulaFinal)
        assertTrue(e.pontosExtras!!.contains("1,0 ponto por atividade"))
        assertEquals("Computação numérica e o método de eliminação de Gauss.", e.assuntos["TE1"])
        assertTrue(e.assuntos.getValue("P1").endsWith("raízes de funções."))
        assertEquals(4, e.assuntos.size)
        assertTrue(e.bibliografia!!.startsWith("1. CAMPOS"))
    }

    @Test fun planoSemExtrasNaoInventaNada() {
        val e = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\nMP = (P1 + P2)/2\nBibliografia").extras
        assertEquals(LeitorPlano.Extras(), e)
    }

    @Test fun formulaComPorcentagemEMultiplicacaoImplicita() {
        val r = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\nNF = 40% P1 + 40% P2 + 20% T\nMédia final = (NF + PF)/2\nBibliografia básica:")
        assertEquals(mapOf("P1" to "0.4", "P2" to "0.4", "T" to "0.2"), pesos(r))
    }

    @Test fun mediaAritmeticaDeTresProvas() {
        val r = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\nMP = (P1 + P2 + P3)/3\nFREQUÊNCIA:")
        assertEquals(3, r.avaliacoes.size)
        assertTrue(r.avaliacoes.all { it.peso.compareTo(BigDecimal("0.3333")) == 0 })
    }

    @Test fun porcentagensSoltas() {
        val r = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\n- Prova P1: 35%\n- Prova P2: 35%\n- Trabalho TR: 30%\nBibliografia")
        assertEquals(mapOf("P1" to "0.35", "P2" to "0.35", "TR" to "0.3"), pesos(r))
        assertEquals(TipoAvaliacao.TRABALHO, r.avaliacoes.last().tipo)
    }

    @Test fun pesoN() {
        val r = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\nP1 com peso 2, P2 com peso 3 e L1 com peso 1.\nBibliografia")
        assertEquals(mapOf("P1" to "2", "P2" to "3", "L1" to "1"), pesos(r))
    }

    @Test fun semNadaEntendivelNaoInventa() {
        val r = LeitorPlano.ler("Critérios / Processo de avaliação da Aprendizagem :\nA avaliação será contínua e participativa.\nBibliografia")
        assertTrue(r.avaliacoes.isEmpty())
        assertEquals("não encontrado", r.origem)
    }
}
