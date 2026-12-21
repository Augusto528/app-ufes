package br.ufes.appufes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import java.io.File
import java.io.InputStream

/** Backup = cópia do arquivo SQLite. Restaurar valida o arquivo e guarda uma cópia do estado atual antes. */
class Backup(private val context: Context, private val banco: () -> BancoApp) {

    fun exportar(destino: Uri) {
        val saida = context.contentResolver.openOutputStream(destino) ?: error("Não foi possível abrir o destino")
        saida.use { out -> arquivoAtual().inputStream().use { it.copyTo(out) } }
    }

    /** Arquivo do banco com tudo gravado nele (checkpoint do WAL). Leia logo; o app continua escrevendo depois. */
    fun arquivoAtual(): File {
        banco().openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        return context.getDatabasePath(BancoApp.NOME)
    }

    /** Valida e substitui o banco. Depois disso o processo precisa ser reiniciado. */
    fun restaurar(origem: Uri) {
        val temp = File(context.cacheDir, "restaurar.db")
        val entrada = context.contentResolver.openInputStream(origem) ?: error("Não foi possível abrir o arquivo")
        entrada.use { copiar(it, temp) }
        restaurarArquivo(temp)
    }

    /** Valida [temp] e troca o banco por ele (guardando o atual). Depois disso o processo precisa ser reiniciado. */
    fun restaurarArquivo(origem: File) {
        validar(origem)
        // Converte para a versão atual ANTES de trocar: se a cópia antiga não migra, o banco atual fica intacto.
        val temp = migrar(origem)
        val atual = context.getDatabasePath(BancoApp.NOME)
        banco().close()
        if (atual.exists()) atual.copyTo(File(context.filesDir, "antes-da-restauracao.db"), overwrite = true)
        File(atual.path + "-wal").delete()
        File(atual.path + "-shm").delete()
        temp.copyTo(atual, overwrite = true)
        temp.delete()
        if (origem != temp) origem.delete()
    }

    /**
     * Devolve um arquivo na versão atual do banco: o próprio [arquivo] se já está, senão uma cópia migrada pelo Room
     * (num banco à parte, sem tocar no atual). Lança IllegalArgumentException se a cópia antiga não puder ser convertida.
     */
    fun migrar(arquivo: File): File {
        val versao = SQLiteDatabase.openDatabase(arquivo.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
        if (versao == BancoApp.VERSAO) return arquivo
        val nome = "migrando.db"
        val tmp = context.getDatabasePath(nome).also { it.parentFile?.mkdirs() }
        context.deleteDatabase(nome)
        arquivo.copyTo(tmp, overwrite = true)
        try {
            val b = androidx.room.Room.databaseBuilder(context, BancoApp::class.java, nome).build()
            try { b.openHelper.writableDatabase } finally { b.close() }
            val saida = File(context.cacheDir, "migrado.db")
            tmp.copyTo(saida, overwrite = true)
            return saida
        } catch (e: Exception) {
            throw IllegalArgumentException("Não consegui converter essa cópia (versão $versao) para a versão atual do app.", e)
        } finally { context.deleteDatabase(nome) }
    }

    /**
     * Copia os dados de [arquivo] para dentro do banco aberto, numa transação só, sem reiniciar o app:
     * as telas se atualizam sozinhas. Devolve false (sem mexer em nada) se o arquivo é de outra versão do banco.
     */
    fun aplicarAoVivo(arquivo: File): Boolean {
        validar(arquivo)
        SQLiteDatabase.openDatabase(arquivo.path, null, SQLiteDatabase.OPEN_READONLY).use { r ->
            if (r.version != BancoApp.VERSAO) return false
            val tabelas = tabelas { r.rawQuery(it, null) }
            banco().runInTransaction {
                val w = banco().openHelper.writableDatabase
                w.execSQL("PRAGMA defer_foreign_keys = ON")
                // Apaga tudo antes de inserir: os ON DELETE CASCADE não levam linhas já copiadas.
                tabelas.forEach { w.delete("`$it`", null, null) }
                for (t in tabelas) r.rawQuery("SELECT * FROM `$t`", null).use { c ->
                    while (c.moveToNext()) {
                        val v = ContentValues()
                        for (i in 0 until c.columnCount) {
                            val n = c.getColumnName(i)
                            when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> v.putNull(n)
                                Cursor.FIELD_TYPE_INTEGER -> v.put(n, c.getLong(i))
                                Cursor.FIELD_TYPE_FLOAT -> v.put(n, c.getDouble(i))
                                Cursor.FIELD_TYPE_BLOB -> v.put(n, c.getBlob(i))
                                else -> v.put(n, c.getString(i))
                            }
                        }
                        w.insert("`$t`", SQLiteDatabase.CONFLICT_ABORT, v)
                    }
                }
            }
        }
        return true
    }

    /** Este aparelho já tem matérias ou semestres (não é uma instalação vazia). Ler no IO. */
    fun temDados(): Boolean = banco().openHelper.readableDatabase
        .query("SELECT EXISTS(SELECT 1 FROM semestre) OR EXISTS(SELECT 1 FROM disciplina)").use { it.moveToFirst() && it.getInt(0) == 1 }

    /** Resumo (SHA-256) do conteúdo de todas as tabelas, sem depender da ordem das linhas: muda só se os dados mudarem. */
    fun assinatura(): String {
        val db = banco().openHelper.readableDatabase
        val md = java.security.MessageDigest.getInstance("SHA-256")
        for (t in tabelas { db.query(it) }) {
            md.update("#$t\n".toByteArray())
            val linhas = db.query("SELECT * FROM `$t`").use { c ->
                buildList {
                    while (c.moveToNext()) add((0 until c.columnCount).joinToString("\u0001") { i ->
                        when (c.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> "\u0000"
                            Cursor.FIELD_TYPE_BLOB -> c.getBlob(i).contentToString()
                            else -> c.getString(i)
                        }
                    })
                }
            }
            linhas.sorted().forEach { md.update(it.toByteArray()); md.update(byteArrayOf(10)) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        /** Tabelas de dados do app (sem as internas do SQLite, do Android e do Room). */
        private fun tabelas(consulta: (String) -> Cursor): List<String> =
            consulta("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table') ORDER BY name")
                .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

        private fun copiar(entrada: InputStream, destino: File) =
            destino.outputStream().use { entrada.copyTo(it) }

        /** Lança IllegalArgumentException com a explicação se o arquivo não for um backup válido. */
        fun validar(arquivo: File) {
            val cabecalho = ByteArray(16)
            val lidos = arquivo.inputStream().use { it.read(cabecalho) }
            require(lidos == 16 && String(cabecalho, Charsets.US_ASCII) == "SQLite format 3\u0000") {
                "O arquivo não é um backup do App UFES."
            }
            SQLiteDatabase.openDatabase(arquivo.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                require(db.version in 1..BancoApp.VERSAO) {
                    "Backup de uma versão mais nova do app (${db.version}). Atualize o app antes de restaurar."
                }
                db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('semestre','disciplina')", null)
                    .use { require(it.count == 2) { "O arquivo não é um backup do App UFES." } }
            }
        }
    }
}
