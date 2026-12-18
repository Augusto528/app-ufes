package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
class BancoTest {
    private lateinit var banco: BancoApp

    @Before fun abrir() {
        banco = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BancoApp::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun fechar() = banco.close()

    @Test fun primeiroSemestreViraAtualESoUmEhAtual() = runTest {
        val a = banco.semestres().criar("2026/1")
        val b = banco.semestres().criar("2026/2")
        assertEquals(a, banco.semestres().atual().first()?.id)
        banco.semestres().definirAtual(b)
        val todos = banco.semestres().todos().first()
        assertEquals(listOf(b), todos.filter { it.atual }.map { it.id })
    }

    @Test fun notaGuardadaSemPerdaDePrecisao() = runTest {
        val s = banco.semestres().criar("2025/2")
        val id = banco.disciplinas().inserir(
            Disciplina(semestreId = s, nome = "Cálculo III", creditos = 4, notaFinal = BigDecimal("8.124136996204591"), situacao = SituacaoDisciplina.APROVADO),
        )
        assertEquals(BigDecimal("8.124136996204591"), banco.disciplinas().porId(id)?.notaFinal)
    }

    @Test fun arquivadaSomeDaListaMasNaoEhApagada() = runTest {
        val s = banco.semestres().criar("2026/2")
        val id = banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Física IV"))
        banco.disciplinas().definirArquivada(id, true)
        assertTrue(banco.disciplinas().doSemestre(s, incluirArquivadas = false).first().isEmpty())
        assertEquals(1, banco.disciplinas().doSemestre(s, incluirArquivadas = true).first().size)
    }

    @Test fun excluirSemestreApagaSuasDisciplinas() = runTest {
        val s = banco.semestres().criar("2026/2")
        val id = banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Sinais e Sistemas"))
        banco.semestres().excluir(banco.semestres().todos().first().single())
        assertEquals(null, banco.disciplinas().porId(id))
    }

    @Test fun limitePadraoEh25PorCentoDaCargaHoraria() {
        assertEquals(15, Disciplina(semestreId = 1, nome = "X", cargaHoraria = 60).limiteFaltasEfetivo)
        assertEquals(10, Disciplina(semestreId = 1, nome = "X", cargaHoraria = 60, limiteFaltas = 10).limiteFaltasEfetivo)
    }

    @Test fun avaliacoesSaoApagadasComADisciplinaENotaNulaNaoViraZero() = runTest {
        val s = banco.semestres().criar("2026/2")
        val d = banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Eletromagnetismo I"))
        banco.avaliacoes().inserir(br.ufes.appufes.data.Avaliacao(disciplinaId = d, nome = "P1", nota = BigDecimal("8"), status = br.ufes.appufes.dominio.StatusAvaliacao.CORRIGIDA))
        banco.avaliacoes().inserir(br.ufes.appufes.data.Avaliacao(disciplinaId = d, nome = "P2"))
        val lista = banco.avaliacoes().doSemestre(s).first()
        assertEquals(2, lista.size)
        val r = br.ufes.appufes.dominio.MotorNotas.calcular(lista.map { it.item() }, banco.disciplinas().porId(d)!!.regra)
        assertEquals(0, r.mediaParcial!!.compareTo(BigDecimal("8")))
        banco.disciplinas().excluir(banco.disciplinas().porId(d)!!)
        assertTrue(banco.avaliacoes().doSemestre(s).first().isEmpty())
    }
}
