package br.ufes.appufes

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Horario
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.Widgets
import br.ufes.appufes.ui.MesDoWidget
import br.ufes.appufes.ui.TipoWidget
import br.ufes.appufes.ui.WidgetVistas
import br.ufes.appufes.ui.destinoDoAtalho
import br.ufes.appufes.ui.telas.DadosWidgets
import br.ufes.appufes.ui.theme.Etiquetas
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/** Matérias, datas e notas fictícias. Quarta, 14/10/2026, 10:40. */
@RunWith(RobolectricTestRunner::class)
class WidgetsTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val agora = LocalDateTime.of(2026, 10, 14, 10, 40)
    private val hoje = agora.toLocalDate()
    private lateinit var banco: BancoApp
    private lateinit var leitor: DadosWidgets

    @Before fun abrir() {
        banco = Room.inMemoryDatabaseBuilder(ctx, BancoApp::class.java).allowMainThreadQueries().build()
        leitor = DadosWidgets(banco.semestres(), banco.disciplinas(), banco.avaliacoes(), banco.categorias(), banco.frequencia())
    }

    @After fun fechar() = banco.close()

    private suspend fun materia(semestre: Long, nome: String, dia: DayOfWeek, hora: Int, vararg notas: Pair<String?, LocalDate>): Long {
        val id = banco.disciplinas().inserir(Disciplina(semestreId = semestre, nome = nome, creditos = 4, cargaHoraria = 60, sala = "Sala 1"))
        banco.frequencia().salvarHorario(Horario(disciplinaId = id, diaSemana = dia, inicio = LocalTime.of(hora, 0), fim = LocalTime.of(hora + 2, 0), unidades = 2, vigenciaInicio = LocalDate.of(2026, 8, 10), vigenciaFim = LocalDate.of(2026, 12, 16)))
        notas.forEachIndexed { i, (nota, data) ->
            banco.avaliacoes().inserir(Avaliacao(disciplinaId = id, nome = "P${i + 1}", data = data, nota = nota?.let(::BigDecimal), status = if (nota == null) StatusAvaliacao.PENDENTE else StatusAvaliacao.CORRIGIDA))
        }
        return id
    }

    private suspend fun semestreFicticio(): Long {
        val s = banco.semestres().criar("2026/2")
        materia(s, "Matéria Um", DayOfWeek.WEDNESDAY, 8, "6" to hoje.minusDays(20), null to hoje.plusDays(3))
        return materia(s, "Matéria Dois", DayOfWeek.WEDNESDAY, 10, null to hoje.minusDays(1), null to hoje.plusDays(30))
    }

    private fun textos(v: View): List<String> = when {
        v.visibility != View.VISIBLE -> emptyList()
        v is ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
        v is TextView -> listOf(v.text.toString()).filter { it.isNotEmpty() }
        else -> emptyList()
    }

    /** Aplica o widget como a tela inicial faria; falha se ele usar algo que RemoteViews não aceita. */
    private fun mostrar(tipo: TipoWidget, d: Widgets.Dados?): View = WidgetVistas(ctx, tipo, 7, agora).montar(d).apply(ctx, FrameLayout(ctx))

    @Test fun cadaWidgetMostraOsDadosDoBanco() = runTest {
        semestreFicticio()
        val d = leitor.ler(agora)
        fun tem(tipo: TipoWidget, vararg esperado: String) = textos(mostrar(tipo, d)).let { t -> esperado.forEach { assertTrue("$tipo: faltou \"$it\" em $t", it in t) } }
        tem(TipoWidget.HOJE, "Aulas de hoje", "Quarta", "✓", "agora", "termina em 1h20 · Sala 1")
        tem(TipoWidget.PROXIMAS, "2 próximas", "em 3 dias", "17", "OUT", "Matéria Um")
        tem(TipoWidget.FALTAS, "0h de 15h · sobram 15h")
        tem(TipoWidget.NOTAS, "2026/2 · parcial", "6,00", "Próxima: P2 · Matéria Um · em 3 dias")
        tem(TipoWidget.PASSAR, "meta 7,0", "80%", "P2 8,0/10", "70%")
        tem(TipoWidget.LANCAR, "1 sem nota", "Matéria Dois", "P1")
        tem(TipoWidget.GRADE, "agora: Matéria Dois".replace("Matéria", "Maté."))
        tem(TipoWidget.SITES, "8 de 10", "Portal do Aluno", "aluno.ufes.br")
        tem(TipoWidget.MES_FALTAS, "Outubro de 2026", "Faltei hoje")
        tem(TipoWidget.MES_UFES, "Outubro de 2026", "Nenhuma data da UFES neste mês.")
    }

    @Test fun semSemestreOuSemBancoNenhumWidgetQuebra() = runTest {
        val vazio = leitor.ler(agora)
        TipoWidget.entries.forEach { t -> assertTrue("$t", textos(mostrar(t, vazio)).size > 1); assertTrue("$t", textos(mostrar(t, null)).size > 1) }
    }

    @Test fun faltarHojeMarcaTodasAsAulasDeHojeEDesfazVoltaComoEra() = runTest {
        semestreFicticio()
        val antes = leitor.ler(agora)
        assertEquals(Widgets.FaltaDeHoje.MARCAR, antes.hojeFalta)
        leitor.faltarHoje(hoje, true)
        val depois = leitor.ler(agora)
        assertEquals(Widgets.FaltaDeHoje.DESFAZER, depois.hojeFalta)
        assertEquals(listOf("Matéria Dois", "Matéria Um"), depois.diasComFalta.getValue(hoje).map { it.materia }.sorted())
        assertEquals(listOf(2, 2), depois.faltas.map { it.horas })
        textos(mostrar(TipoWidget.MES_FALTAS, depois)).let { assertTrue("Desfazer" in it && "Faltei hoje" !in it) }
        leitor.faltarHoje(hoje, false)
        assertEquals(antes, leitor.ler(agora))
        // Domingo: sem aula, sem botão.
        assertEquals(Widgets.FaltaDeHoje.SEM_AULA, leitor.ler(agora.plusDays(4)).hojeFalta)
    }

    @Test fun materiaEncerradaNaoPedeNota() = runTest {
        val id = semestreFicticio()
        banco.disciplinas().atualizar(banco.disciplinas().porId(id)!!.copy(situacao = SituacaoDisciplina.APROVADO, notaFinal = BigDecimal("8")))
        val p = leitor.ler(agora).passar.single { it.materia.id == id }
        assertEquals("Aprovado" to Widgets.EstadoPassar.ENCERRADA, p.texto to p.estado)
    }

    @Test fun toqueAbreATelaCertaENadaDeFora() {
        TipoWidget.entries.forEach { t ->
            assertNotNull(t.name, destinoDoAtalho(t.atalho))
            val v = mostrar(t, null)
            v.findViewById<View>(android.R.id.background).performClick()
            val i = shadowOf(ctx as android.app.Application).nextStartedActivity
            assertEquals(t.atalho, i.getStringExtra("atalho"))
        }
        assertEquals("materia/12", destinoDoAtalho("materia/12"))
        listOf("materia/x", "disciplina?id=0", "", "materia/{id}").forEach { assertNull(it, destinoDoAtalho(it)) }
    }

    @Test fun mesEscolhidoValeSoNoMesmoDia() {
        val dezembro = YearMonth.of(2026, 12)
        MesDoWidget.guardar(ctx, 7, dezembro, hoje)
        assertEquals(dezembro, MesDoWidget.ler(ctx, 7, hoje))
        assertEquals(YearMonth.of(2026, 10), MesDoWidget.ler(ctx, 7, hoje.plusDays(1)))
        assertTrue("Dezembro de 2026" in textos(mostrar(TipoWidget.MES_UFES, null)))
        MesDoWidget.esquecer(ctx, intArrayOf(7))
        assertEquals(YearMonth.of(2026, 10), MesDoWidget.ler(ctx, 7, hoje))
    }

    @Test fun todosEstaoNaListaDeWidgetsDoCelular() {
        val i = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(ctx.packageName)
        val declarados = ctx.packageManager.queryBroadcastReceivers(i, 0).map { it.activityInfo.name }
        TipoWidget.entries.forEach { assertTrue(it.name, it.classe.name in declarados) }
    }

    @Test fun coresDasMateriasSaoAsDoTemaEscuro() {
        Etiquetas.claro = false
        assertEquals(Etiquetas.materias.map { it.toArgb() }, Widgets.CORES_MATERIAS)
    }
}
