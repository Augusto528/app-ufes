package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.ImportadorPlano
import br.ufes.appufes.dominio.LeitorPlano
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.math.BigDecimal

/** Importa o plano de Algoritmos Numéricos (texto do PDF real) numa matéria e confere o que foi salvo. */
@RunWith(RobolectricTestRunner::class)
class ImportadorPlanoTest {
    private lateinit var banco: BancoApp

    @Before fun abrir() {
        banco = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BancoApp::class.java).allowMainThreadQueries().build()
    }

    @After fun fechar() = banco.close()

    @Test fun criaAvaliacoesGuardaPlanoENaoDuplicaNemApagaOQueVoceDigitou() = runTest {
        val r = LeitorPlano.ler(File("src/test/resources/plano-ensino-algoritmos-numericos.txt").readText())
        val s = banco.semestres().criar("2026/2")
        val id = banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Algoritmos Numéricos", creditos = 4, professor = "Meu professor"))
        banco.avaliacoes().inserir(Avaliacao(disciplinaId = id, nome = "P1", nota = BigDecimal("8"), peso = BigDecimal.ONE))

        assertEquals(3, ImportadorPlano.aplicar(banco, id, r))
        assertEquals(0, ImportadorPlano.aplicar(banco, id, r)) // de novo: nada duplicado

        val avs = banco.avaliacoes().listaDaDisciplina(id).associateBy { it.nome }
        assertEquals(setOf("P1", "TE1", "TE2", "P2"), avs.keys)
        assertEquals(BigDecimal("8"), avs.getValue("P1").nota) // nota digitada preservada
        assertEquals(0, avs.getValue("P1").peso.compareTo(BigDecimal("0.35"))) // peso passa a ser o do plano
        assertEquals(0, avs.getValue("TE1").peso.compareTo(BigDecimal("0.15")))
        assertEquals("Computação numérica e o método de eliminação de Gauss.", avs.getValue("TE1").observacoes)
        assertEquals(true, avs.getValue("P1").observacoes.endsWith("raízes de funções.")) // assunto preenchido na existente

        val d = banco.disciplinas().porId(id)!!
        assertEquals(0, d.mediaAprovacao.compareTo(BigDecimal("6.7")))
        assertEquals(4, d.creditos) // não sobrescreve o que já tinha
        assertEquals(60, d.cargaHoraria) // estava vazio: vem do plano
        assertEquals("Meu professor", d.professor)

        val p = banco.planos().observar(id).first()!!
        assertEquals("06.1 N", p.turma)
        assertEquals(15, p.horasLaboratorio)
        assertEquals(3, p.listaPreRequisitos.size)
        assertEquals(7, p.listaTopicos.size)
        assertEquals(60, p.listaTopicos.sumOf { it.second ?: 0 })
        assertEquals("Média final = (MP + PF)/2", p.formulaFinal)
    }
}
