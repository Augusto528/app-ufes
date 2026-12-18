package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorOferta
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek

/** Lê o PDF real da oferta 2027/1 (documento público do colegiado) com o mesmo código do app. */
@RunWith(RobolectricTestRunner::class)
class ImportadorOfertaTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test fun lePdfRealESalva() = runTest {
        val o = javaClass.classLoader!!.getResourceAsStream("oferta-2027-1.pdf").use { ImportadorOferta.lerPdf(ctx, it) }
        assertEquals("2027/1", o.semestre)
        assertEquals(71, o.disciplinas.size)
        val intro = o.disciplinas.first { it.codigo == "ELE15923" }
        assertEquals("Introdução à Engenharia Elétrica", intro.nome)
        assertEquals(1, intro.periodo)
        assertEquals(DayOfWeek.TUESDAY, intro.turmas.single().blocos.single().dia)
        assertNull(o.disciplinas.first { it.codigo == "ELE16012" }.periodo)

        val banco = Room.inMemoryDatabaseBuilder(ctx, BancoApp::class.java).allowMainThreadQueries().build()
        ImportadorOferta.salvar(banco, o, null)
        val salva = banco.ofertas().ultima().first()!!
        assertEquals(o, salva.oferta)
        banco.close()
    }
}
