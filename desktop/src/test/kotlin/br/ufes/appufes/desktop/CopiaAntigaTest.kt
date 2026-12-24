package br.ufes.appufes.desktop

import androidx.room.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal

/** Cópias do Drive e backups gravados por versões antigas do app do celular abrem no PC (só dados fictícios). */
class CopiaAntigaTest {
    private val esquemas = File("../app/schemas/br.ufes.appufes.data.BancoApp")
    private val versaoAtual = esquemas.listFiles()!!.maxOf { it.nameWithoutExtension.toInt() }

    private fun pasta() = java.nio.file.Files.createTempDirectory("ufes").toFile()
    private val prefs get() = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/teste-${System.nanoTime()}")

    /** Cria [arquivo] como a versão [versao] do app criava (a partir do esquema guardado no Git), com um semestre fictício. */
    private fun criarAntigo(versao: Int, arquivo: File, dados: SQLiteConnection.() -> Unit = {}) {
        val esquema = JSONObject(File(esquemas, "$versao.json").readText()).getJSONObject("database")
        val db = BundledSQLiteDriver().open(arquivo.path)
        try {
            val entidades = esquema.getJSONArray("entities")
            for (i in 0 until entidades.length()) {
                val e = entidades.getJSONObject(i)
                fun criar(o: JSONObject) = db.execSQL(o.getString("createSql").replace("\${TABLE_NAME}", e.getString("tableName")))
                criar(e)
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) criar(indices.getJSONObject(j))
            }
            val setup = esquema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO semestre(id, nome, atual) VALUES (1, '2026/1', 1)")
            db.dados()
            db.execSQL("PRAGMA user_version = $versao")
        } finally { db.close() }
    }

    private suspend fun BancoPc.versao() = useReaderConnection { c -> c.usePrepared("PRAGMA user_version") { it.step(); it.getLong(0).toInt() } }

    /** Importa pelo mesmo caminho da sincronização e devolve o banco novo aberto. */
    private suspend fun importar(copia: File, dir: File) = Dados.importar(Dados.abrir(File(dir, "app-ufes.db")), copia, dir, prefs)

    @Test fun copiaDeTodaVersaoAntigaAbreNoPc() = runBlocking {
        assertTrue(versaoAtual > 1)
        for (v in 1..versaoAtual) {
            val dir = pasta()
            val copia = File(dir, "baixado.db").also { criarAntigo(v, it) }
            val novo = importar(copia, dir)
            assertEquals("v$v", "2026/1", novo.semestres().atual().first()?.nome)
            assertEquals("v$v: o BancoPc tem de estar na mesma versão do BancoApp", versaoAtual, novo.versao())
            novo.close()
        }
    }

    /** O caso relatado: "A migration from 8 to 10 was required but not found". */
    @Test fun copiaDaVersao8MantemNotasEAnexos() = runBlocking {
        val dir = pasta()
        val copia = File(dir, "baixado.db")
        criarAntigo(8, copia) {
            execSQL(
                "INSERT INTO disciplina(id, semestreId, nome, codigo, professor, creditos, cargaHoraria, sala, situacao, optativa, arquivada, observacoes, metodoMedia, mediaAprovacao, temProvaFinal, mediaMinimaFinal, limitarAvaliacao, limitarCategoria, limitarMedia) " +
                    "VALUES (10, 1, 'Circuitos I', '', '', 4, 60, '', 'CURSANDO', 0, 0, '', 'PONDERADA', '7', 1, '5', 0, 1, 1)",
            )
            execSQL("INSERT INTO avaliacao(id, disciplinaId, nome, tipo, peso, notaMaxima, nota, status, observacoes) VALUES (5, 10, 'P1', 'PROVA', '1', '10', '8.5', 'CORRIGIDA', '')")
            execSQL("INSERT INTO anotacao(id, disciplinaId, texto, arquivo, criadaEm) VALUES (3, 10, 'quadro', 'abc.jpg', '2026-12-01')")
            execSQL("INSERT INTO anotacao(id, disciplinaId, texto, arquivo, criadaEm) VALUES (4, 10, 'só texto', '', '2026-12-02')")
        }
        val novo = importar(copia, dir)
        assertEquals(BigDecimal("8.5"), novo.avaliacoes().daDisciplina(10).first().single().nota)
        assertEquals(setOf(3L, 4L), novo.extras().anotacoes(10).first().map { it.id }.toSet())
        assertEquals(listOf(3L to "abc.jpg"), novo.extras().arquivos().first().map { it.anotacaoId to it.arquivo })
        novo.close()
    }
}
