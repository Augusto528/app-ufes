package br.ufes.appufes.dominio

import br.ufes.appufes.dominio.StatusAvaliacao.CORRIGIDA
import br.ufes.appufes.dominio.StatusAvaliacao.PENDENTE
import br.ufes.appufes.dominio.StatusAvaliacao.REALIZADA
import br.ufes.appufes.dominio.TipoAvaliacao.PROVA
import br.ufes.appufes.dominio.TipoAvaliacao.PROVA_FINAL
import br.ufes.appufes.dominio.TipoAvaliacao.SUBSTITUTIVA
import br.ufes.appufes.dominio.TipoAvaliacao.TRABALHO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode

class MotorNotasTest {
    private var proximoId = 1L
    private fun d(v: String) = BigDecimal(v)
    private fun av(peso: String, nota: String?, tipo: TipoAvaliacao = PROVA, max: String = "10", status: StatusAvaliacao? = null) =
        ItemAvaliacao(proximoId++, tipo, d(peso), d(max), nota?.let(::d), status ?: if (nota != null) CORRIGIDA else PENDENTE)

    private fun assertNum(esperado: String, valor: BigDecimal?, casas: Int = 10) =
        assertEquals(d(esperado).setScale(casas, RoundingMode.HALF_UP), valor!!.setScale(casas, RoundingMode.HALF_UP))

    @Test fun exemploDoEnunciadoDuasProvasP1Oito() {
        val r = MotorNotas.calcular(listOf(av("1", "8"), av("1", null)))
        assertNum("8", r.mediaParcial)
        assertNum("4", r.pontuacaoAcumulada)
        assertNum("6", r.necessariaNasRestantes)
        assertNum("9", r.maximoPossivel)
        assertEquals(1, r.pendentes)
        assertEquals(Situacao.EM_ANDAMENTO, r.situacao)
        assertNull("sem simulação não há média final", r.mediaProjetada)
        assertNull(r.notaFinal)
    }

    @Test fun pendenteNaoContaComoZeroNaMediaParcial() {
        val r = MotorNotas.calcular(listOf(av("0.3", "6"), av("0.3", null), av("0.4", null)))
        assertNum("6", r.mediaParcial)
        assertNum("1.8", r.pontuacaoAcumulada)
    }

    @Test fun realizadaSemNotaAindaEhPendente() {
        val r = MotorNotas.calcular(listOf(av("1", "9"), av("1", null, status = REALIZADA)))
        assertEquals(1, r.pendentes)
        assertNum("9", r.mediaParcial)
    }

    @Test fun pesosQueSomamUm() {
        val r = MotorNotas.calcular(listOf(av("0.3", "9"), av("0.3", "8.5"), av("0.3", "8.4"), av("0.1", "8.2")))
        assertNum("8.59", r.notaFinal)
        assertEquals(Situacao.APROVADO, r.situacao)
    }

    @Test fun pesosQueNaoSomamUm() {
        val r = MotorNotas.calcular(listOf(av("0.3333", "7.8"), av("0.3333", "7.1"), av("0.34", "8.6"), av("0.1", "11", max = "10")))
        assertNum("8.124136996204591", r.notaFinal, 12)
    }

    @Test fun semPesosViraMediaSimples() {
        val r = MotorNotas.calcular(listOf(av("0", "5.3"), av("0", "7.4"), av("0", "8.6")))
        assertNum("7.1", r.notaFinal)
    }

    @Test fun simulacaoDaMediaProjetada() {
        val p2 = av("1", null)
        val r = MotorNotas.calcular(listOf(av("1", "8"), p2), simulacoes = mapOf(p2.id to d("5")))
        assertNum("6.5", r.mediaProjetada)
        assertNum("8", r.mediaParcial)
    }

    @Test fun somaDePontosUsaANotaMaxima() {
        val r = MotorNotas.calcular(
            listOf(av("0", "25", max = "30"), av("0", "28", max = "30"), av("0", null, max = "40")),
            RegraAprovacao(metodo = MetodoMedia.SOMA_PONTOS),
        )
        assertNum("5.3", r.pontuacaoAcumulada)
        assertNum("8.8333333333", r.mediaParcial)
        assertNum("4.25", r.necessariaNasRestantes)
    }

    @Test fun substitutivaTrocaAMenorProvaSeForMaior() {
        val r = MotorNotas.calcular(listOf(av("1", "4"), av("1", "8"), av("0", "9", SUBSTITUTIVA)))
        assertNum("8.5", r.notaFinal)
    }

    @Test fun substitutivaMenorNaoPiora() {
        val r = MotorNotas.calcular(listOf(av("1", "6"), av("1", "8"), av("0", "5", SUBSTITUTIVA)))
        assertNum("7", r.notaFinal)
    }

    @Test fun substitutivaNaoTrocaTrabalho() {
        val r = MotorNotas.calcular(listOf(av("1", "2", TRABALHO), av("1", "6"), av("0", "9", SUBSTITUTIVA)))
        assertNum("5.5", r.mediaSemestre)
    }

    @Test fun mediaAbaixoDeSeteVaiParaFinalComNotaNecessaria() {
        val r = MotorNotas.calcular(listOf(av("1", "6"), av("1", "5")))
        assertEquals(Situacao.EM_PROVA_FINAL, r.situacao)
        assertNum("5.5", r.mediaSemestre)
        assertNum("4.5", r.notaNecessariaNaFinal)
        assertNull(r.notaFinal)
    }

    @Test fun aprovadoNaFinalUsaMediaAritmetica() {
        val r = MotorNotas.calcular(listOf(av("1", "6"), av("1", "5"), av("0", "6", PROVA_FINAL)))
        assertEquals(Situacao.APROVADO_NA_FINAL, r.situacao)
        assertNum("5.75", r.notaFinal)
    }

    @Test fun reprovadoNaFinal() {
        val r = MotorNotas.calcular(listOf(av("1", "4"), av("1", "4"), av("0", "5", PROVA_FINAL)))
        assertEquals(Situacao.REPROVADO, r.situacao)
        assertNum("4.5", r.notaFinal)
    }

    @Test fun semProvaFinalAbaixoDaMediaReprova() {
        val r = MotorNotas.calcular(listOf(av("1", "6")), RegraAprovacao(temProvaFinal = false))
        assertEquals(Situacao.REPROVADO, r.situacao)
    }

    @Test fun jaGarantidoPrecisaDeZero() {
        val r = MotorNotas.calcular(listOf(av("0.9", "9"), av("0.1", null)))
        assertNum("0", r.necessariaNasRestantes)
    }

    @Test fun impossivelPassarDiretoPrecisaMaisQueDez() {
        val r = MotorNotas.calcular(listOf(av("1", "2"), av("1", null)))
        assertNum("12", r.necessariaNasRestantes)
        assertNum("6", r.maximoPossivel)
    }

    @Test fun notaMaximaDiferenteDeDezENormalizada() {
        val r = MotorNotas.calcular(listOf(av("1", "15", max = "20"), av("1", "8")))
        assertNum("7.75", r.notaFinal)
    }

    @Test fun semAvaliacoes() {
        val r = MotorNotas.calcular(emptyList())
        assertEquals(Situacao.SEM_NOTAS, r.situacao)
        assertNull(r.mediaParcial)
    }

    @Test fun atencaoSoComAvaliacoesJaAplicadas() {
        // 4 provas de mesmo peso, só a primeira com nota 8: acumulado 2,0, mas não pede atenção.
        val ok = MotorNotas.calcular(listOf(av("1", "8"), av("1", null), av("1", null), av("1", null)))
        assertEquals(false, MotorNotas.precisaAtencao(ok, d("7")))
        // Nota 3 na primeira: ainda dá pra passar (precisa de 8,33), mas a média do que já saiu está abaixo de 7.
        val baixa = MotorNotas.calcular(listOf(av("1", "3"), av("1", null), av("1", null), av("1", null)))
        assertEquals(true, MotorNotas.precisaAtencao(baixa, d("7")))
        // Nada corrigido: sem alerta.
        val nada = MotorNotas.calcular(listOf(av("1", null), av("1", null)))
        assertEquals(false, MotorNotas.precisaAtencao(nada, d("7")))
    }
}

class MotorNotasCategoriasTest {
    private fun d(v: String) = BigDecimal(v)
    private fun av(id: Long, cat: Long?, nota: String?, max: String = "10", peso: String = "1") =
        ItemAvaliacao(id, PROVA, d(peso), d(max), nota?.let(::d), if (nota != null) CORRIGIDA else PENDENTE, cat)
    private fun num(esperado: String, v: BigDecimal?) = assertEquals(d(esperado).setScale(8, RoundingMode.HALF_UP), v!!.setScale(8, RoundingMode.HALF_UP))
    private val testes = CategoriaNotas(1, d("1"), CalculoCategoria.SOMA, false)
    private val provas = CategoriaNotas(2, d("3"), CalculoCategoria.MEDIA, false)

    @Test fun categoriasComPesos() {
        // Testes (peso 1, soma): 4/5 + 3/5 = 7/10 → 7. Provas (peso 3, média): 8 e 6 → 7... e 9 → (8+6+9)/3
        val avs = listOf(av(1, 1, "4", "5"), av(2, 1, "3", "5"), av(3, 2, "8"), av(4, 2, "6"), av(5, 2, "10"))
        val r = MotorNotas.calcular(avs, config = ConfigNotas(listOf(testes, provas)))
        num("7.75", r.notaFinal) // (7×1 + 8×3) / 4
    }

    @Test fun descartaAMenorSoQuandoTodasTemNota() {
        val c = ConfigNotas(listOf(provas.copy(descartarMenor = true)))
        val parcial = MotorNotas.calcular(listOf(av(1, 2, "4"), av(2, 2, "9"), av(3, 2, null)), config = c)
        num("6.5", parcial.mediaParcial) // ainda não descarta
        // precisa de x tal que média das duas maiores entre {4, 9, x} ≥ 7: x = 5
        num("5", parcial.necessariaNasRestantes)
        val fim = MotorNotas.calcular(listOf(av(1, 2, "4"), av(2, 2, "9"), av(3, 2, "6")), config = c)
        num("7.5", fim.notaFinal)
    }

    @Test fun notaAcimaDoValorELimites() {
        val avs = listOf(av(1, 1, "10.5"), av(2, 1, "10"))
        num("10", MotorNotas.calcular(avs, config = ConfigNotas(listOf(testes))).notaFinal) // categoria ≤ 10
        num("10.25", MotorNotas.calcular(avs, config = ConfigNotas(listOf(testes), limitarCategoria = false, limitarMedia = false)).notaFinal)
        num("10", MotorNotas.calcular(listOf(av(1, null, "10.5"), av(2, null, "10")), config = ConfigNotas(limitarAvaliacao = true)).notaFinal)
    }

    @Test fun pontosExtrasEmCadaDestino() {
        val avs = listOf(av(1, 1, "6"), av(2, null, "6"))
        val cfg = ConfigNotas(listOf(testes))
        num("6.5", MotorNotas.calcular(avs, config = cfg.copy(extras = listOf(PontoExtra(d("0.5"), DestinoExtra.MEDIA, null)))).mediaSemestre)
        num("6.5", MotorNotas.calcular(avs, config = cfg.copy(extras = listOf(PontoExtra(d("1"), DestinoExtra.CATEGORIA, 1)))).mediaSemestre)
        num("6.5", MotorNotas.calcular(avs, config = cfg.copy(extras = listOf(PontoExtra(d("1"), DestinoExtra.AVALIACAO, 2)))).mediaSemestre)
    }

    @Test fun notaDeCadaCategoria() {
        val avs = listOf(av(1, 1, "4", "5"), av(2, 1, null, "5"), av(3, 2, "6"), av(4, 2, "8"), av(5, null, "2"))
        val cfg = ConfigNotas(listOf(testes, provas), listOf(PontoExtra(d("0.5"), DestinoExtra.CATEGORIA, 2), PontoExtra(d("1"), DestinoExtra.MEDIA, null)))
        num("8", MotorNotas.notaDaCategoria(avs, RegraAprovacao(), cfg, 1)) // a pendente não conta
        num("7.5", MotorNotas.notaDaCategoria(avs, RegraAprovacao(), cfg, 2)) // com o extra dela, sem o da média
        assertNull(MotorNotas.notaDaCategoria(listOf(av(1, 1, null)), RegraAprovacao(), cfg, 1))
    }

    @Test fun substitutivaSoMudaACategoriaDaMenorProva() {
        val sub = av(9, null, "9").copy(tipo = SUBSTITUTIVA)
        val avs = listOf(av(1, 1, "5"), av(2, 2, "3"), sub)
        val cfg = ConfigNotas(listOf(testes, provas))
        num("5", MotorNotas.notaDaCategoria(avs, RegraAprovacao(), cfg, 1))
        num("9", MotorNotas.notaDaCategoria(avs, RegraAprovacao(), cfg, 2))
    }

    @Test fun semCategoriasContinuaIgual() {
        val avs = listOf(av(1, null, "8", peso = "0.4"), av(2, null, null, peso = "0.6"))
        val r = MotorNotas.calcular(avs)
        num("8", r.mediaParcial); num("3.2", r.pontuacaoAcumulada); num("6.3333333333", r.necessariaNasRestantes)
    }
}

/** "Precisa de" na escala da avaliação que falta (Augusto: avaliação valendo 3 aparecia como se valesse 10). */
class NecessariaNaEscalaTest {
    private fun d(v: String) = BigDecimal(v)

    @Test fun pendenteQueVale3() {
        val avs = listOf(
            ItemAvaliacao(1, PROVA, d("0.7"), d("10"), d("7"), CORRIGIDA),
            ItemAvaliacao(2, TRABALHO, d("0.3"), d("3"), null, PENDENTE),
        )
        val r = MotorNotas.calcular(avs)
        // 0,7 × 7 = 4,9; faltam 2,1 de 0,3 × 10 = 70% do valor do trabalho: 7 na escala 0–10, 2,1 de 3.
        assertEquals(0, d("7").compareTo(r.necessariaNasRestantes))
        assertEquals(listOf(d("2.10") to d("3")), MotorNotas.naEscala(r.necessariaNasRestantes!!, avs))
    }

    @Test fun pendentesComValoresDiferentes() {
        val avs = listOf(
            ItemAvaliacao(1, PROVA, d("1"), d("10"), null, PENDENTE),
            ItemAvaliacao(2, TRABALHO, d("1"), d("3"), null, PENDENTE),
            ItemAvaliacao(3, PROVA_FINAL, d("0"), d("10"), null, PENDENTE),
        )
        assertEquals(listOf(d("2.10") to d("3"), d("7.00") to d("10")), MotorNotas.naEscala(d("7"), avs))
    }
}
