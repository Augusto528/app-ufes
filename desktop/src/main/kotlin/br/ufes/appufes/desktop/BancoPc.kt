package br.ufes.appufes.desktop

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import br.ufes.appufes.data.*
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * Mesmo esquema do BancoApp do celular (mesmas entidades e versão): o Room confere a identidade ao abrir,
 * então um backup do celular abre aqui sem conversão. Mudou o BancoApp: mudar aqui também.
 */
@Database(
    entities = [Semestre::class, Disciplina::class, Avaliacao::class, Horario::class, Aula::class, Feriado::class, Concluida::class, PlanoEnsino::class, PlanoMatricula::class, AtividadeComplementar::class, Anotacao::class, Contato::class, Categoria::class, PontoExtraSalvo::class, OfertaSalva::class, ArquivoAnexo::class],
    version = 10,
    exportSchema = false,
)
@TypeConverters(Conversores::class)
abstract class BancoPc : RoomDatabase() {
    abstract fun semestres(): SemestreDao
    abstract fun disciplinas(): DisciplinaDao
    abstract fun avaliacoes(): AvaliacaoDao
    abstract fun frequencia(): FrequenciaDao
    abstract fun historico(): HistoricoDao
    abstract fun planos(): PlanoEnsinoDao
    abstract fun extras(): ExtrasDao
    abstract fun categorias(): CategoriaDao
    abstract fun ofertas(): OfertaDao

    /** Grava o histórico lido do PDF numa transação só (no celular: ImportadorHistorico.aplicar). */
    suspend fun aplicarHistorico(m: List<PlanoHistorico.Mudanca>): Int =
        useWriterConnection { it.immediateTransaction { PlanoHistorico.aplicar(semestres(), disciplinas(), m) } }
}

object Dados {
    /** %APPDATA%\UFES no Windows; ~/.ufes nos outros sistemas. */
    val pasta: File = (System.getenv("APPDATA")?.let { File(it, "UFES") } ?: File(System.getProperty("user.home"), ".ufes")).apply { mkdirs() }
    val arquivo = File(pasta, "app-ufes.db")

    fun abrir(destino: File = arquivo): BancoPc =
        Room.databaseBuilder<BancoPc>(destino.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    /**
     * Troca os dados do PC pelo backup do celular (Ajustes › Backup › Salvar). Confere o arquivo abrindo-o antes;
     * o banco atual fica guardado em antes-da-importacao.db. Devolve o banco novo aberto.
     */
    suspend fun importar(atual: BancoPc, backup: File): BancoPc {
        val teste = File(pasta, "importando.db")
        backup.copyTo(teste, overwrite = true)
        val conferido = abrir(teste)
        try { conferido.semestres().quantidadeAtuais() } // falha se não for um banco do app nesta versão
        finally { conferido.close() }
        atual.close()
        if (arquivo.exists()) arquivo.copyTo(File(pasta, "antes-da-importacao.db"), overwrite = true)
        listOf("-wal", "-shm").forEach { File(arquivo.path + it).delete() }
        teste.copyTo(arquivo, overwrite = true)
        listOf("", "-wal", "-shm").forEach { File(teste.path + it).delete() }
        return abrir()
    }
}
