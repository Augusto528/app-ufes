package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class LeitorHistoricoTest {
    private val texto = javaClass.classLoader!!.getResource("historico-parcial.txt")!!.readText()

    @Test
    fun leTodasAsMateriasComNomesDeDuasLinhas() {
        val r = LeitorHistorico.ler(texto)
        assertEquals(20, r.linhas.size)
        assertEquals(listOf(6, 7, 7), r.linhas.groupBy { it.semestre }.values.map { it.size })
        val nomes = r.linhas.associate { it.codigo to it.nome }
        assertEquals("INTRODUÇÃO À ENGENHARIA ELÉTRICA", nomes["ELE15923"])
        assertEquals("LABORATÓRIO DE QUÍMICA PARA ENGENHARIA", nomes["QUI15928"])
        assertEquals("PROGRAMAÇÃO ORIENTADA A OBJETOS", nomes["INF15933"])
        assertEquals("DESENHO ASSISTIDO POR COMPUTADOR", nomes["ELE15929"])
        assertEquals("METODOLOGIA DA PESQUISA CIENTÍFICA", nomes["ELE15938"])
        assertEquals("CÁLCULO III", nomes["MAT15936"])
        val c = r.linhas.first { it.codigo == "ELE15934" }
        assertEquals(LeitorHistorico.Linha("2026/1", "ELE15934", "CIRCUITOS ELÉTRICOS I", 4, 75, BigDecimal("8.60"), "AP"), c)
        // todas reconhecidas pela matriz do app
        assertEquals(emptyList<String>(), r.linhas.filter { CatalogoCurso.buscar(it.codigo, it.nome) == null }.map { it.nome })
    }

    @Test
    fun crCalculadoBateComOCrDoHistorico() {
        val r = LeitorHistorico.ler(texto)
        assertEquals(BigDecimal("7.56"), r.crOficial)
        assertEquals(62, r.linhas.sumOf { it.creditos })
        val cr = MotorCR.calcular(r.linhas.map { MotorCR.Tentativa(it.media!!, it.creditos) })!!
        // Σ(nota×cr)/Σcr com as médias publicadas = 469,15/62 = 7,5669...; o histórico mostra 7.56 (duas casas sem arredondar).
        assertEquals(BigDecimal("7.5669354839"), cr)
        assertEquals(r.crOficial, cr.setScale(2, RoundingMode.DOWN))
    }

    @Test
    fun situacoesSemMedia() {
        val r = LeitorHistorico.ler(
            "2026/2\n" +
                "ELE15999 ELETROMAGNETISMO I 4 \t60 \tMT \tDisciplinas Obrigatórias \tDoutorado : DOCENTE\n" +
                "MAT15998 EQUAÇÕES DIFERENCIAIS 4 \t60 \t00,00 \tRF \tDisciplinas Obrigatórias\n" +
                "FIS15997 FÍSICA III 4 \t60 \t03,50 \tRN \tDisciplinas Obrigatórias\n",
        )
        assertEquals(listOf("MT", "RF", "RN"), r.linhas.map { it.situacao })
        assertNull(r.linhas[0].media)
        assertEquals(BigDecimal("3.50"), r.linhas[2].media)
        assertNull(r.crOficial)
    }

    @Test
    fun nomeLegivel() {
        assertEquals("Introdução à Engenharia Elétrica", LeitorHistorico.nomeLegivel("INTRODUÇÃO À ENGENHARIA ELÉTRICA"))
        assertEquals("Cálculo III", LeitorHistorico.nomeLegivel("CÁLCULO III"))
    }
}
