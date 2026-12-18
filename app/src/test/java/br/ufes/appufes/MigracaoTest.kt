package br.ufes.appufes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.dominio.MetodoMedia
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.math.BigDecimal

/**
 * Cria o banco exatamente como cada versão antiga do app criava (a partir do esquema exportado no Git),
 * abre com a versão atual e confere que nada se perdeu. O Room valida o esquema ao abrir.
 */
@RunWith(RobolectricTestRunner::class)
class MigracaoTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun criarBancoNaVersao(versao: Int, nome: String, dados: SQLiteDatabase.() -> Unit) {
        val esquema = JSONObject(File("schemas/br.ufes.appufes.data.BancoApp/$versao.json").readText()).getJSONObject("database")
        val arquivo = ctx.getDatabasePath(nome).apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(arquivo, null).use { db ->
            val entidades = esquema.getJSONArray("entities")
            for (i in 0 until entidades.length()) {
                val e = entidades.getJSONObject(i)
                val tabela = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", tabela))
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tabela))
            }
            val setup = esquema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.dados()
            db.version = versao
        }
    }

    @Test fun v1ParaAtualPreservaDadosEAplicaRegraDaUfes() = runTest {
        val nome = "migracao-v1.db"
        criarBancoNaVersao(1, nome) {
            execSQL("INSERT INTO semestre(id, nome, atual) VALUES (1, '2026/1', 1)")
            execSQL(
                "INSERT INTO disciplina(id, semestreId, nome, codigo, professor, creditos, cargaHoraria, sala, situacao, notaFinal, optativa, arquivada, observacoes) " +
                    "VALUES (10, 1, 'Cálculo I', 'MAT1', 'Prof', 6, 90, '', 'APROVADO', '7.5', 0, 0, '')",
            )
        }
        val banco = androidx.room.Room.databaseBuilder(ctx, BancoApp::class.java, nome).allowMainThreadQueries().build()
        val d = banco.disciplinas().porId(10)!!
        assertEquals("Cálculo I", d.nome)
        assertEquals(BigDecimal("7.5"), d.notaFinal)
        assertEquals(MetodoMedia.PONDERADA, d.metodoMedia)
        assertEquals(0, d.mediaAprovacao.compareTo(BigDecimal("7")))
        assertEquals(0, d.mediaMinimaFinal.compareTo(BigDecimal("5")))
        assertEquals(true, d.temProvaFinal)
        banco.close()
    }

    @Test fun v2ParaAtualPreservaAvaliacoesECriaTabelasDeFrequencia() = runTest {
        val nome = "migracao-v2.db"
        criarBancoNaVersao(2, nome) {
            execSQL("INSERT INTO semestre(id, nome, atual) VALUES (1, '2026/1', 1)")
            execSQL(
                "INSERT INTO disciplina(id, semestreId, nome, codigo, professor, creditos, cargaHoraria, sala, situacao, optativa, arquivada, observacoes, metodoMedia, mediaAprovacao, temProvaFinal, mediaMinimaFinal) " +
                    "VALUES (10, 1, 'Circuitos I', '', '', 4, 60, '', 'CURSANDO', 0, 0, '', 'PONDERADA', '7', 1, '5')",
            )
            execSQL("INSERT INTO avaliacao(id, disciplinaId, nome, tipo, peso, notaMaxima, nota, status, observacoes) VALUES (5, 10, 'P1', 'PROVA', '1', '10', '8.5', 'CORRIGIDA', '')")
        }
        val banco = androidx.room.Room.databaseBuilder(ctx, BancoApp::class.java, nome).allowMainThreadQueries().build()
        val av = banco.avaliacoes().daDisciplina(10).first().single()
        assertEquals(BigDecimal("8.5"), av.nota)
        assertEquals(0, banco.frequencia().listaFeriados().size)
        banco.close()
    }

    @Test fun v9ParaAtualLevaOArquivoDaAnotacaoParaOsAnexos() = runTest {
        val nome = "migracao-v9.db"
        criarBancoNaVersao(9, nome) {
            execSQL("INSERT INTO semestre(id, nome, atual) VALUES (1, '2026/2', 1)")
            execSQL(
                "INSERT INTO disciplina(id, semestreId, nome, codigo, professor, creditos, cargaHoraria, sala, situacao, optativa, arquivada, observacoes, metodoMedia, mediaAprovacao, temProvaFinal, mediaMinimaFinal, limitarAvaliacao, limitarCategoria, limitarMedia) " +
                    "VALUES (10, 1, 'Circuitos I', '', '', 4, 60, '', 'CURSANDO', 0, 0, '', 'PONDERADA', '7', 1, '5', 0, 1, 1)",
            )
            execSQL("INSERT INTO anotacao(id, disciplinaId, texto, arquivo, criadaEm) VALUES (3, 10, 'quadro', 'abc.jpg', '2026-12-01')")
            execSQL("INSERT INTO anotacao(id, disciplinaId, texto, arquivo, criadaEm) VALUES (4, 10, 'só texto', '', '2026-12-02')")
            execSQL("INSERT INTO oferta(semestre, dados, escolhas) VALUES ('2027/1', '[]', 'ELE1|01')")
        }
        val banco = androidx.room.Room.databaseBuilder(ctx, BancoApp::class.java, nome).allowMainThreadQueries().build()
        val anotacoes = banco.extras().anotacoes(10).first()
        assertEquals(setOf(3L, 4L), anotacoes.map { it.id }.toSet())
        assertEquals(listOf(""), anotacoes.map { it.arquivo }.distinct())
        val arquivos = banco.extras().arquivos().first()
        assertEquals(listOf(3L to "abc.jpg"), arquivos.map { it.anotacaoId to it.arquivo })
        val o = banco.ofertas().ultima().first()!!
        assertEquals(mapOf("ELE1" to "01"), o.turmasEscolhidas)
        assertEquals(emptyMap<String, String>(), o.turmas(true))
        // Anexo geral (sem matéria) agora é permitido.
        banco.extras().salvarAnexo(br.ufes.appufes.data.Anotacao(disciplinaId = null, texto = "geral"), emptyList())
        assertEquals(3, banco.extras().todasAnotacoes().first().size)
        banco.close()
    }
}
