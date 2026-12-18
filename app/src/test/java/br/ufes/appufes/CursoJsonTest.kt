package br.ufes.appufes

import br.ufes.appufes.data.CursoJson
import br.ufes.appufes.dominio.CatalogoCurso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CursoJsonTest {
    @Test fun matrizPadraoIdaEVolta() {
        val c = CursoJson.ler(CursoJson.escrever(CatalogoCurso.PADRAO))
        assertEquals(CatalogoCurso.PADRAO, c)
    }

    @Test fun arquivoDoSiteIgualAoPadrao() {
        // Cópia de cursos/engenharia-eletrica-2022.json do site: se a matriz mudar, atualizar os dois.
        val texto = javaClass.getResource("/cursos/engenharia-eletrica-2022.json")!!.readText()
        assertEquals(CatalogoCurso.PADRAO, CursoJson.ler(texto))
    }

    @Test fun indiceEPpcPeloAnoDeEntrada() {
        val cursos = CursoJson.lerIndice(
            """{"formato":1,"cursos":[{"id":"x","curso":"X","campus":"Goiabeiras","ppcs":[
               {"ppc":"2013","arquivo":"x-2013.json","desde":2013},{"ppc":"2022","arquivo":"x-2022.json","desde":2022}]}]}""",
        )
        val x = cursos.single()
        assertEquals("2013", CursoJson.ppcDoAno(x, 2019)?.ppc)
        assertEquals("2022", CursoJson.ppcDoAno(x, 2024)?.ppc)
        assertEquals("2013", CursoJson.ppcDoAno(x, 2010)?.ppc) // antes do primeiro: o mais antigo
    }

    @Test fun recusaPreRequisitoForaDaLista() {
        val r = runCatching {
            CursoJson.ler("""{"id":"x","curso":"X","ppc":"1","horas":{},"disciplinas":[{"nome":"B","ch":60,"pre":["A"]}]}""")
        }
        assertTrue(r.exceptionOrNull()?.message.orEmpty().contains("A"))
    }
}
