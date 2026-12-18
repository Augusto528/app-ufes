package br.ufes.appufes.desktop

import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLITE_DATA_BLOB
import androidx.sqlite.SQLITE_DATA_NULL
import br.ufes.appufes.data.DriveApi
import br.ufes.appufes.dominio.DecisaoSync
import br.ufes.appufes.dominio.DecisaoSync.Acao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Sincronização do PC com a mesma cópia do celular (ufes.db na pasta oculta do Drive), com a mesma regra (DecisaoSync):
 * se os dois lados mudaram, vale a mudança mais recente e a outra versão fica guardada em %APPDATA%\UFES.
 * Receber troca o banco do PC (como Importar), por isso devolve o banco novo.
 * shortcut: não sincroniza os arquivos dos anexos (só o banco); fazer se o PC ganhar a tela de anexos.
 */
object SyncPc {
    private const val ARQUIVO = "ufes.db"
    private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/sync")
    private val trava = Mutex()

    val ultimaVez: String? get() = prefs.get("ultima", null)

    /** Resumo (SHA-256) do conteúdo de todas as tabelas, sem depender da ordem das linhas (como Backup.assinatura no celular). */
    suspend fun assinatura(banco: BancoPc): String = banco.useReaderConnection { c ->
        val tabelas = c.usePrepared("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table') ORDER BY name") { st ->
            buildList { while (st.step()) add(st.getText(0)) }
        }
        val md = MessageDigest.getInstance("SHA-256")
        for (t in tabelas) {
            md.update("#$t\n".toByteArray())
            val linhas = c.usePrepared("SELECT * FROM `$t`") { st ->
                buildList {
                    while (st.step()) add((0 until st.getColumnCount()).joinToString("\u0001") { i ->
                        when (st.getColumnType(i)) {
                            SQLITE_DATA_NULL -> "\u0000"
                            SQLITE_DATA_BLOB -> st.getBlob(i).contentToString()
                            else -> st.getText(i)
                        }
                    })
                }
            }
            linhas.sorted().forEach { md.update(it.toByteArray()); md.update(byteArrayOf(10)) }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Anota a hora da última mudança feita no PC (para decidir conflitos); chamada de tempos em tempos. */
    suspend fun conferirMudanca(banco: BancoPc) {
        val a = assinatura(banco)
        if (a != prefs.get("vista", null)) { prefs.put("vista", a); prefs.putLong("mudanca_em", System.currentTimeMillis()) }
    }

    private fun identidade(a: DriveApi.Arquivo) = "${a.id}:${a.md5 ?: a.versao}"

    private fun carimbo() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))

    /** Devolve o banco em uso depois da sincronização (outro, se veio a cópia do Drive) e o que aconteceu. */
    suspend fun sincronizar(banco: BancoPc, api: DriveApi = DriveApi(Google.tokenAcesso())): Pair<BancoPc, String> = trava.withLock {
        withContext(Dispatchers.IO) {
            conferirMudanca(banco)
            val remoto = api.buscarTodos(ARQUIVO).firstOrNull()
            val base = prefs.get("base_id", null)
            val sig = assinatura(banco)
            var acao = DecisaoSync.decidir(remoto?.let(::identidade), base, base == null || sig != prefs.get("assinatura", null))
            if (acao == Acao.CONFLITO) {
                // Primeiro contato do PC com a cópia do celular: vale a do Drive (o PC costuma começar vazio).
                acao = if (base == null || DecisaoSync.driveVence(remoto!!.modificado, prefs.getLong("mudanca_em", 0))) Acao.BAIXAR else {
                    api.baixar(remoto.id, File(Dados.pasta, "conflito-drive-${carimbo()}.db"))
                    Acao.ENVIAR
                }
                if (acao == Acao.BAIXAR) Dados.arquivo.copyTo(File(Dados.pasta, "conflito-pc-${carimbo()}.db"), overwrite = true)
            }
            val r = when (acao) {
                Acao.NADA -> banco to "Nada novo"
                Acao.ENVIAR -> {
                    banco.useWriterConnection { c -> c.usePrepared("PRAGMA wal_checkpoint(FULL)") { it.step() } }
                    val copia = File(Dados.pasta, "envio.db")
                    Dados.arquivo.copyTo(copia, overwrite = true)
                    val novo = try { if (remoto == null) api.criar(ARQUIVO, copia) else api.atualizar(remoto.id, copia) } finally { copia.delete() }
                    prefs.put("base_id", identidade(novo)); prefs.put("assinatura", sig)
                    banco to "Enviado ao Drive"
                }
                Acao.BAIXAR -> {
                    val temp = File(Dados.pasta, "baixado.db")
                    api.baixar(remoto!!.id, temp)
                    val novo = try { Dados.importar(banco, temp) } finally { temp.delete() }
                    val s = assinatura(novo)
                    prefs.put("base_id", identidade(remoto)); prefs.put("assinatura", s); prefs.put("vista", s)
                    novo to "Recebido do celular"
                }
                Acao.CONFLITO -> error("conflito já resolvido acima")
            }
            prefs.put("ultima", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + " · " + r.second)
            prefs.flush()
            r
        }
    }

    /** Ao desconectar: a próxima conexão trata a cópia do Drive como desconhecida (vale a mais recente). */
    fun esquecer() { listOf("base_id", "assinatura", "ultima").forEach(prefs::remove) }
}
