package br.ufes.appufes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.Backup
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    @Test fun exportaERestauraOsMesmosDados() = runTest {
        var banco = BancoApp.criar(ctx).also { it.openHelper.writableDatabase }
        val backup = Backup(ctx) { banco }
        val s = banco.semestres().criar("2026/2")
        banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Circuitos Elétricos II", creditos = 4))

        val arquivo = File(ctx.cacheDir, "copia.db")
        backup.exportar(android.net.Uri.fromFile(arquivo))
        Backup.validar(arquivo)

        banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Depois do backup"))
        backup.restaurar(android.net.Uri.fromFile(arquivo))

        banco = BancoApp.criar(ctx)
        assertEquals(listOf("Circuitos Elétricos II"), banco.disciplinas().todas().map { it.nome })
        banco.close()
    }

    @Test fun aplicaAoVivoSemReiniciarEAssinaturaAcompanhaOsDados() = runTest {
        // "Outro aparelho": banco com dados próprios, exportado como o Drive guardaria.
        ctx.deleteDatabase(BancoApp.NOME)
        val outro = BancoApp.criar(ctx)
        val s2 = outro.semestres().criar("2026/2")
        outro.disciplinas().inserir(Disciplina(semestreId = s2, nome = "Eletromagnetismo", creditos = 4))
        val arquivo = File(ctx.cacheDir, "drive.db")
        Backup(ctx) { outro }.exportar(android.net.Uri.fromFile(arquivo))
        val assinaturaOutro = Backup(ctx) { outro }.assinatura()
        outro.close()

        ctx.deleteDatabase(BancoApp.NOME)
        val banco = BancoApp.criar(ctx)
        val backup = Backup(ctx) { banco }
        val s = banco.semestres().criar("2026/1")
        banco.disciplinas().inserir(Disciplina(semestreId = s, nome = "Só aqui"))
        val antes = backup.assinatura()
        assertEquals("ler não muda a assinatura", antes, backup.assinatura())

        assertEquals(true, kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { backup.aplicarAoVivo(arquivo) })
        assertEquals(listOf("Eletromagnetismo"), banco.disciplinas().todas().map { it.nome })
        assertEquals(assinaturaOutro, backup.assinatura())
        assertEquals(false, antes == backup.assinatura())
        banco.close()
    }

    @Test fun recusaArquivoQueNaoEhBackup() {
        val lixo = File(ctx.cacheDir, "lixo.db").apply { writeText("isto não é um banco") }
        assertThrows(IllegalArgumentException::class.java) { Backup.validar(lixo) }
    }

    @Test fun recusaBancoSqliteDeOutroApp() {
        val outro = File(ctx.cacheDir, "outro.db").apply { delete() }
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(outro, null).use {
            it.execSQL("CREATE TABLE contatos(id INTEGER)")
            it.version = 1
        }
        assertThrows(IllegalArgumentException::class.java) { Backup.validar(outro) }
    }
}
