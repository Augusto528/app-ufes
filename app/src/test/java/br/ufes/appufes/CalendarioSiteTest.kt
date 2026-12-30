package br.ufes.appufes

import br.ufes.appufes.data.CalendarioSite
import br.ufes.appufes.dominio.CalendarioUfes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CalendarioSiteTest {
    @After fun volta() = CalendarioUfes.usarEmbutido()

    @Test fun arquivoDoSiteIgualAoEmbutido() {
        // Cópia de calendario.json do site: se as datas embutidas mudarem, atualizar os dois.
        val (eventos, semestres) = CalendarioSite.ler(javaClass.getResource("/calendario.json")!!.readText())
        assertEquals(CalendarioUfes.embutidos(), eventos)
        assertEquals(CalendarioUfes.semestresEmbutidos(), semestres)
    }

    @Test fun calendarioDoSiteSubstituiOEmbutido() {
        val (e, s) = CalendarioSite.ler("""{"formato":1,"eventos":[{"inicio":"2030-03-01","nome":"Teste","tipo":"PRAZO"}],"semestres":[{"nome":"2030/1","inicio":"2030-03-01","fim":"2030-07-01"}]}""")
        CalendarioUfes.usar(e, s)
        assertEquals(listOf("Teste"), CalendarioUfes.eventos.map { it.nome })
        assertEquals(2030, CalendarioUfes.periodo("2030/1")!!.first.year)
    }

    @Test fun arquivoRuimELancaErro() {
        assertThrows(Exception::class.java) { CalendarioSite.ler("""{"formato":1,"eventos":[]}""") }
        assertThrows(Exception::class.java) { CalendarioSite.ler("""{"formato":9,"eventos":[{"inicio":"2030-03-01","nome":"x","tipo":"PRAZO"}]}""") }
        assertThrows(Exception::class.java) { CalendarioSite.ler("""{"formato":1,"eventos":[{"inicio":"2030-03-05","fim":"2030-03-01","nome":"x","tipo":"PRAZO"}]}""") }
    }
}
