package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorHorario
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Monta um PDF com as palavras do Horário Individual de exemplo nas mesmas posições (sem nome e matrícula),
 * lê com o mesmo código do app e importa no banco.
 */
@RunWith(RobolectricTestRunner::class)
class ImportadorHorarioTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var banco: BancoApp

    @Before fun abrir() {
        banco = Room.inMemoryDatabaseBuilder(ctx, BancoApp::class.java).allowMainThreadQueries().build()
    }

    @After fun fechar() = banco.close()

    private fun pdfDeExemplo(): ByteArray {
        PDFBoxResourceLoader.init(ctx)
        val linhas = javaClass.getResource("/horario-individual-2026-2.tsv")!!.readText().lines().filter { it.isNotBlank() }
        PDDocument().use { doc ->
            val pagina = PDPage(PDRectangle.A4)
            doc.addPage(pagina)
            val altura = pagina.mediaBox.height
            PDPageContentStream(doc, pagina).use { cs ->
                for (l in linhas) {
                    val c = l.split("\t")
                    val tamanho = (c[4].toFloat() - c[2].toFloat()).coerceIn(6f, 14f)
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, tamanho)
                    cs.newLineAtOffset(c[1].toFloat(), altura - c[4].toFloat() + 2f)
                    cs.showText(c[0])
                    cs.endText()
                }
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    @Test fun pdfViraSemestreMateriasHorariosEAulas() = runTest {
        val lido = ImportadorHorario.lerPdf(ctx, ByteArrayInputStream(pdfDeExemplo()))
        assertEquals("2026/2", lido.semestre)
        assertEquals(7, lido.materias.size)

        val inicio = LocalDate.of(2026, 8, 10)
        val fim = LocalDate.of(2026, 12, 14)
        val r = ImportadorHorario.importar(banco, lido, "2026/2", inicio, fim)
        assertEquals(7, r.novasMaterias)
        assertEquals(15, r.novosHorarios)

        val sem = banco.semestres().atual().first()!!
        assertEquals("2026/2", sem.nome)
        assertEquals(inicio, sem.inicio)
        val ds = banco.disciplinas().listaDoSemestre(sem.id).associateBy { it.nome }
        val se = ds.getValue("Sistemas Embarcados I")
        assertEquals(90, se.cargaHoraria); assertEquals(5, se.creditos); assertEquals(22, se.limiteFaltasEfetivo)
        assertEquals(true, ds.getValue("Visão Computacional").optativa)
        assertEquals("ELE15983", ds.getValue("Visão Computacional").codigo)

        // Segundas de 10/08 a 14/12/2026: 19 encontros de 2 h.
        val aulasSe = banco.frequencia().aulas(se.id).first()
        assertEquals(19, aulasSe.count { it.data.dayOfWeek == DayOfWeek.MONDAY })
        assertEquals(setOf(2), aulasSe.map { it.unidades }.toSet())

        // Importar de novo não duplica nada.
        val de_novo = ImportadorHorario.importar(banco, lido, "2026/2", inicio, fim)
        assertEquals(0, de_novo.novasMaterias); assertEquals(0, de_novo.novosHorarios)
    }
}
