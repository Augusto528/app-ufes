package br.ufes.appufes.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Semestre::class, Disciplina::class, Avaliacao::class, Horario::class, Aula::class, Feriado::class, Concluida::class, PlanoEnsino::class, PlanoMatricula::class, AtividadeComplementar::class, Anotacao::class, Contato::class, Categoria::class, PontoExtraSalvo::class, OfertaSalva::class, ArquivoAnexo::class, Professor::class],
    version = BancoApp.VERSAO,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9), AutoMigration(from = 9, to = 10, spec = Migracao9para10::class), AutoMigration(from = 10, to = 11)],
)
@TypeConverters(Conversores::class)
abstract class BancoApp : RoomDatabase() {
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

    companion object {
        const val NOME = "app-ufes.db"
        const val VERSAO = 11

        // Sem fallbackToDestructiveMigration: se faltar migração, o app falha em vez de apagar seus dados.
        fun criar(context: Context): BancoApp =
            Room.databaseBuilder(context, BancoApp::class.java, NOME).build()

        /**
         * Abre o banco; se o arquivo for de uma versão antiga que não migra (ou estiver corrompido), guarda-o como
         * "banco-com-problema-*.db", desliga a sincronização (para não enviar um banco vazio por cima do Drive) e começa vazio.
         * O app nunca fecha por causa de dados antigos. [Recuperado.arquivo] diz o que foi guardado.
         */
        fun abrirSeguro(context: Context): BancoApp {
            val b = criar(context)
            try { b.openHelper.writableDatabase; return b } catch (e: Exception) {
                if (e is android.database.sqlite.SQLiteFullException || e is android.database.sqlite.SQLiteDiskIOException) throw e
                runCatching { b.close() }
                val atual = context.getDatabasePath(NOME)
                val guardado = java.io.File(context.filesDir, "banco-com-problema-" + System.currentTimeMillis() + ".db")
                runCatching { atual.copyTo(guardado, overwrite = true) }
                context.deleteDatabase(NOME)
                context.getSharedPreferences("sync", Context.MODE_PRIVATE).edit().putBoolean("ativo", false).commit()
                context.getSharedPreferences("recuperacao", Context.MODE_PRIVATE).edit().putString("arquivo", guardado.name).commit()
                return criar(context)
            }
        }

        /** Nome do arquivo guardado pela última recuperação ainda não avisada (e já limpa o aviso). */
        fun avisoDeRecuperacao(context: Context): String? {
            val p = context.getSharedPreferences("recuperacao", Context.MODE_PRIVATE)
            return p.getString("arquivo", null)?.also { p.edit().remove("arquivo").apply() }
        }
    }
}

/** 9→10: anexos com vários arquivos. O arquivo único antigo de cada anotação vira um [ArquivoAnexo]. */
class Migracao9para10 : androidx.room.migration.AutoMigrationSpec {
    override fun onPostMigrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO anexo_arquivo(anotacaoId, arquivo, nome) SELECT id, arquivo, '' FROM anotacao WHERE arquivo != ''")
        db.execSQL("UPDATE anotacao SET arquivo = ''")
    }
}
