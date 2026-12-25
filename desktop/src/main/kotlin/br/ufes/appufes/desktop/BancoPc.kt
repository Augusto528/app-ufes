package br.ufes.appufes.desktop

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.immediateTransaction
import androidx.room.migration.AutoMigrationSpec
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import br.ufes.appufes.data.*
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * Mesmo esquema do BancoApp do celular (mesmas entidades e versão): o Room confere a identidade ao abrir,
 * então um backup do celular abre aqui sem conversão. Cópias de versões antigas do app são convertidas ao abrir,
 * com as mesmas migrações do celular. Mudou o BancoApp (entidades, versão ou migrações): mudar aqui também.
 */
@Database(
    entities = [Semestre::class, Disciplina::class, Avaliacao::class, Horario::class, Aula::class, Feriado::class, Concluida::class, PlanoEnsino::class, PlanoMatricula::class, AtividadeComplementar::class, Anotacao::class, Contato::class, Categoria::class, PontoExtraSalvo::class, OfertaSalva::class, ArquivoAnexo::class, Professor::class],
    version = 11,
    exportSchema = true, // as migrações automáticas leem os esquemas do celular (copiarEsquemas em build.gradle.kts)
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10, spec = Migracao9para10::class),
        AutoMigration(from = 10, to = 11),
    ],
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
    abstract fun professores(): ProfessorDao

    /** Grava o histórico lido do PDF numa transação só (no celular: ImportadorHistorico.aplicar). */
    suspend fun aplicarHistorico(m: List<PlanoHistorico.Mudanca>): Int =
        useWriterConnection { it.immediateTransaction { PlanoHistorico.aplicar(semestres(), disciplinas(), m) } }
}

/** 9→10, igual à do celular: o arquivo único antigo de cada anotação vira um [ArquivoAnexo]. */
class Migracao9para10 : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        connection.execSQL("INSERT INTO anexo_arquivo(anotacaoId, arquivo, nome) SELECT id, arquivo, '' FROM anotacao WHERE arquivo != ''")
        connection.execSQL("UPDATE anotacao SET arquivo = ''")
    }
}

object Dados {
    /** %APPDATA%\UFES no Windows; ~/.ufes nos outros sistemas. */
    val pasta: File = (System.getenv("APPDATA")?.let { File(it, "UFES") } ?: File(System.getProperty("user.home"), ".ufes")).apply { mkdirs() }
    private val ponteiro = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/dados")

    /**
     * Arquivo do banco em uso. Fica num ponteiro (e não num nome fixo) porque no Windows um banco aberto não deixa
     * ser apagado nem sobrescrito: trocar os dados = gravar OUTRO arquivo, abri-lo e só então largar o antigo.
     */
    val arquivo: File get() = arquivoDe(pasta, ponteiro)
    private fun arquivoDe(pasta: File, p: java.util.prefs.Preferences) = File(pasta, p.get("arquivo", "app-ufes.db"))

    fun abrir(destino: File = arquivo): BancoPc =
        Room.databaseBuilder<BancoPc>(destino.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    /** Apaga bancos que sobraram de trocas anteriores (o Windows pode ter segurado o arquivo na hora); falha em silêncio. */
    fun limpar(pasta: File = Dados.pasta, p: java.util.prefs.Preferences = ponteiro) {
        val atual = arquivoDe(pasta, p).name
        pasta.listFiles { f -> f.name.startsWith("app-ufes") && f.name.substringBefore(".db") != atual.substringBefore(".db") && ".db" in f.name }
            ?.forEach { runCatching { it.delete() } }
    }

    /**
     * Troca os dados do PC pelo backup do celular (Ajustes › Backup › Salvar). Grava o backup num arquivo novo e o abre
     * (isso confere se é um banco do app); só depois larga o banco atual, que fica guardado em antes-da-importacao.db.
     * Se qualquer passo falhar, o banco atual continua aberto e intacto. Devolve o banco novo aberto.
     */
    suspend fun importar(atual: BancoPc, backup: File, pasta: File = Dados.pasta, p: java.util.prefs.Preferences = ponteiro): BancoPc {
        val antigo = arquivoDe(pasta, p)
        val destino = File(pasta, "app-ufes-${System.currentTimeMillis()}.db")
        backup.copyTo(destino, overwrite = true)
        val novo = abrir(destino)
        try { novo.semestres().quantidadeAtuais() } // falha se não for um banco do app nesta versão
        catch (e: Throwable) { runCatching { novo.close() }; listOf("", "-wal", "-shm").forEach { runCatching { File(destino.path + it).delete() } }; throw e }
        p.put("arquivo", destino.name); p.flush()
        runCatching { atual.close() }
        runCatching { antigo.copyTo(File(pasta, "antes-da-importacao.db"), overwrite = true) }
        limpar(pasta, p)
        return novo
    }
}
