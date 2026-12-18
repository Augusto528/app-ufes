package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Feriado
import br.ufes.appufes.data.Horario
import br.ufes.appufes.dominio.Chamada
import br.ufes.appufes.dominio.EstadoAula
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class FrequenciaBancoTest {
    private lateinit var banco: BancoApp
    private var disc = 0L

    // Segundas de 02/03/2026 a 30/03/2026: 5 encontros.
    private fun horario() = Horario(
        disciplinaId = disc, diaSemana = DayOfWeek.MONDAY, inicio = LocalTime.of(7, 0), fim = LocalTime.of(8, 40),
        unidades = 2, vigenciaInicio = LocalDate.of(2026, 3, 1), vigenciaFim = LocalDate.of(2026, 3, 31),
    )

    @Before fun abrir() = runTest {
        banco = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), BancoApp::class.java)
            .allowMainThreadQueries().build()
        val s = banco.semestres().criar("2026/1")
        disc = banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Circuitos I", cargaHoraria = 60))
    }

    @After fun fechar() = banco.close()

    private suspend fun aulas() = banco.frequencia().aulas(disc).first().sortedBy { it.data }

    @Test fun horarioGeraUmaAulaPorSemanaSemDuplicar() = runTest {
        val f = banco.frequencia()
        val id = f.salvarHorario(horario())
        assertEquals(5, aulas().size)
        f.gerarAulas(horario().copy(id = id), emptyList())
        assertEquals(5, aulas().size)
        assertTrue(aulas().all { it.unidades == 2 && it.estado == EstadoAula.PREVISTA })
    }

    @Test fun feriadoRemoveAulaPrevistaMasNaoRegistrada() = runTest {
        val f = banco.frequencia()
        f.salvarHorario(horario())
        val primeira = aulas().first() // 02/03
        f.atualizarAula(primeira.copy(estado = EstadoAula.REALIZADA, participei = false, chamada = Chamada.SIM))
        f.adicionarFeriado(Feriado(descricao = "Recesso", inicio = LocalDate.of(2026, 3, 1), fim = LocalDate.of(2026, 3, 10)))
        val depois = aulas()
        assertEquals(4, depois.size) // a de 09/03 saiu; a de 02/03 tinha registro e ficou
        assertTrue(depois.none { it.data == LocalDate.of(2026, 3, 9) })
        assertEquals(EstadoAula.REALIZADA, depois.first().estado)
    }

    @Test fun removerFeriadoDevolveAsAulas() = runTest {
        val f = banco.frequencia()
        f.salvarHorario(horario())
        f.adicionarFeriado(Feriado(descricao = "Carnaval", inicio = LocalDate.of(2026, 3, 16), fim = LocalDate.of(2026, 3, 16)))
        assertEquals(4, aulas().size)
        f.removerFeriado(f.listaFeriados().single())
        assertEquals(5, aulas().size)
    }

    @Test fun editarHorarioPreservaRegistros() = runTest {
        val f = banco.frequencia()
        val id = f.salvarHorario(horario())
        val primeira = aulas().first()
        f.atualizarAula(primeira.copy(estado = EstadoAula.REALIZADA, participei = true))
        f.salvarHorario(horario().copy(id = id, inicio = LocalTime.of(9, 0), fim = LocalTime.of(10, 40)))
        val depois = aulas()
        assertEquals(5, depois.size)
        assertEquals(true, depois.first().participei)
        assertEquals(LocalTime.of(9, 0), depois.last().inicio)
    }
}
