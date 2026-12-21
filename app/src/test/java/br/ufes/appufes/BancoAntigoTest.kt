package br.ufes.appufes

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.Backup
import br.ufes.appufes.data.BancoApp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Dados de versões antigas nunca podem derrubar o app (só dados fictícios). */
@RunWith(RobolectricTestRunner::class)
class BancoAntigoTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    /** Cria [arquivo] como a versão [versao] do app criava, com um semestre fictício. */
    private fun criarAntigo(versao: Int, arquivo: File) {
        val esquema = JSONObject(File("schemas/br.ufes.appufes.data.BancoApp/$versao.json").readText()).getJSONObject("database")
        arquivo.parentFile!!.mkdirs(); arquivo.delete()
        SQLiteDatabase.openOrCreateDatabase(arquivo, null).use { db ->
            val ents = esquema.getJSONArray("entities")
            for (i in 0 until ents.length()) {
                val e = ents.getJSONObject(i); val t = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
                val ind = e.optJSONArray("indices") ?: continue
                for (j in 0 until ind.length()) db.execSQL(ind.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", t))
            }
            val setup = esquema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO semestre(id, nome, atual) VALUES (1, '2026/1', 1)")
            db.version = versao
        }
    }

    @Test fun todaVersaoAntigaRestauraEMigra() {
        for (v in 1 until BancoApp.VERSAO) {
            ctx.deleteDatabase(BancoApp.NOME)
            val origem = File(ctx.cacheDir, "antigo-$v.db")
            criarAntigo(v, origem)
            var banco = BancoApp.criar(ctx).also { it.openHelper.writableDatabase }
            Backup(ctx) { banco }.restaurarArquivo(origem)
            banco = BancoApp.criar(ctx)
            assertEquals("v$v", listOf("2026/1"), banco.openHelper.writableDatabase.query("SELECT nome FROM semestre").use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } })
            assertEquals(BancoApp.VERSAO, banco.openHelper.writableDatabase.version)
            banco.close()
        }
    }

    @Test fun copiaQueNaoMigraNaoTrocaOBancoAtual() {
        ctx.deleteDatabase(BancoApp.NOME)
        val origem = File(ctx.cacheDir, "quebrado.db")
        criarAntigo(3, origem)
        SQLiteDatabase.openDatabase(origem.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.execSQL("DROP TABLE disciplina") } // esquema que não bate
        val banco = BancoApp.criar(ctx).also { it.openHelper.writableDatabase.execSQL("INSERT INTO semestre(nome, atual) VALUES ('atual', 1)") }
        assertThrows(IllegalArgumentException::class.java) { Backup(ctx) { banco }.restaurarArquivo(origem) }
        assertEquals(1L, banco.openHelper.writableDatabase.query("SELECT COUNT(*) FROM semestre").use { it.moveToFirst(); it.getLong(0) })
        banco.close()
    }

    @Test fun abrirSeguroComecaVazioEGuardaOArquivoQuebrado() {
        ctx.deleteDatabase(BancoApp.NOME)
        criarAntigo(4, ctx.getDatabasePath(BancoApp.NOME))
        SQLiteDatabase.openDatabase(ctx.getDatabasePath(BancoApp.NOME).path, null, SQLiteDatabase.OPEN_READWRITE).use { it.execSQL("DROP TABLE disciplina") }
        ctx.getSharedPreferences("sync", Context.MODE_PRIVATE).edit().putBoolean("ativo", true).commit()

        val banco = BancoApp.abrirSeguro(ctx)
        assertEquals(0L, banco.openHelper.writableDatabase.query("SELECT COUNT(*) FROM semestre").use { it.moveToFirst(); it.getLong(0) })
        val guardado = BancoApp.avisoDeRecuperacao(ctx)
        assertNotNull(guardado)
        assertTrue(File(ctx.filesDir, guardado!!).exists())
        assertNull("o aviso aparece uma vez só", BancoApp.avisoDeRecuperacao(ctx))
        assertEquals(false, ctx.getSharedPreferences("sync", Context.MODE_PRIVATE).getBoolean("ativo", true))
        banco.close()
    }

    @Test fun temDadosSoDepoisDeCriarSemestre() {
        ctx.deleteDatabase(BancoApp.NOME)
        val banco = BancoApp.criar(ctx)
        val backup = Backup(ctx) { banco }
        assertEquals(false, backup.temDados())
        banco.openHelper.writableDatabase.execSQL("INSERT INTO semestre(nome, atual) VALUES ('2026/1', 1)")
        assertEquals(true, backup.temDados())
        banco.close()
    }
}
