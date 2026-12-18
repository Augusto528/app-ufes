package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.ImportadorHistorico
import br.ufes.appufes.data.PlanoHistorico.Acao
import br.ufes.appufes.data.Semestre
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.HistoricoPlanilha
import br.ufes.appufes.dominio.LeitorHistorico
import br.ufes.appufes.dominio.MotorCR
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
class ImportadorHistoricoTest {
    private lateinit var banco: BancoApp
    private val lido = LeitorHistorico.ler(javaClass.classLoader!!.getResource("historico-parcial.txt")!!.readText())

    @Before fun abrir() {
        banco = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BancoApp::class.java).allowMainThreadQueries().build()
    }

    @After fun fechar() = banco.close()

    @Test fun atualizaAsNotasDaPlanilhaSemDuplicar() = runTest {
        // Como as versões antigas do app deixaram: notas da planilha, sem código.
        for (r in HistoricoPlanilha.registros) {
            val sid = banco.semestres().porNome(r.semestre)?.id ?: banco.semestres().inserir(Semestre(nome = r.semestre))
            val item = CatalogoCurso.buscar(null, r.nome)!!
            banco.disciplinas().inserir(
                Disciplina(semestreId = sid, nome = r.nome, creditos = item.creditos, cargaHoraria = item.cargaHoraria, situacao = SituacaoDisciplina.APROVADO, notaFinal = BigDecimal(r.nota)),
            )
        }
        val calc1 = banco.disciplinas().todas().first { it.nome == "Cálculo I" }
        banco.disciplinas().atualizar(calc1.copy(observacoes = "minha nota"))
        val plano = ImportadorHistorico.planejar(banco, lido)
        assertEquals(0, plano.count { it.acao == Acao.NOVA })
        assertEquals(20, ImportadorHistorico.aplicar(banco, plano)) // todas ganham código e CH oficial
        val todas = banco.disciplinas().todas()
        assertEquals(20, todas.size)
        assertEquals(BigDecimal("8.60"), todas.first { it.nome == "Circuitos Elétricos I" }.notaFinal)
        assertEquals("ELE15934", todas.first { it.nome == "Circuitos Elétricos I" }.codigo)
        assertEquals("minha nota", todas.first { it.nome == "Cálculo I" }.observacoes)
        assertEquals(BigDecimal("7.5669354839"), MotorCR.calcular(todas.map { MotorCR.Tentativa(it.notaFinal!!, it.creditos) }))
        // segunda vez: nada muda
        assertEquals(true, ImportadorHistorico.planejar(banco, lido).all { it.acao == Acao.IGUAL })
    }

    @Test fun bancoVazioCriaTudoEMoveSemestreErrado() = runTest {
        val s = banco.semestres().inserir(Semestre(nome = "2026/2"))
        banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Cálculo IV"))
        banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Eletromagnetismo I"))
        val plano = ImportadorHistorico.planejar(banco, lido)
        assertEquals(19, plano.count { it.acao == Acao.NOVA })
        ImportadorHistorico.aplicar(banco, plano)
        val todas = banco.disciplinas().todas()
        assertEquals(21, todas.size)
        val calc4 = todas.single { it.nome == "Cálculo IV" }
        assertEquals("2026/1", banco.semestres().porId(calc4.semestreId)!!.nome)
        assertEquals(SituacaoDisciplina.APROVADO, calc4.situacao)
        assertEquals(SituacaoDisciplina.CURSANDO, todas.single { it.nome == "Eletromagnetismo I" }.situacao)
    }
}
