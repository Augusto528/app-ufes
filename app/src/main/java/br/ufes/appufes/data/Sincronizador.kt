package br.ufes.appufes.data

import android.content.Context
import br.ufes.appufes.dominio.DecisaoSync
import br.ufes.appufes.dominio.DecisaoSync.Acao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Sincroniza o banco inteiro com uma cópia na pasta oculta do app no Google Drive do usuário.
 * Com o app aberto roda sozinho (ver AppUfes): envia logo depois de cada mudança e confere o Drive a cada poucos segundos.
 * Quando os dois aparelhos mudaram, vale a mudança mais recente; a versão descartada fica guardada no aparelho.
 */
class Sincronizador(private val ctx: Context, private val backup: Backup) {
    /** PERGUNTAR: primeiro contato com uma cópia do Drive e este aparelho já tem dados: a pessoa escolhe o lado. ATUALIZADO: dados do outro aparelho aplicados com o app aberto. BAIXADO: banco trocado, o app precisa reiniciar. */
    enum class Resultado { NADA, ENVIADO, ATUALIZADO, BAIXADO, PERGUNTAR }
    enum class Escolha { MANTER_ESTE, USAR_DRIVE }

    private val prefs = ctx.getSharedPreferences("sync", Context.MODE_PRIVATE)
    private val trava = Mutex()

    var ativo: Boolean
        get() = prefs.getBoolean("ativo", false)
        set(v) { prefs.edit().putBoolean("ativo", v).commit() }

    val ultimaVez: String? get() = prefs.getString("ultima", null)
    /** Quando a última sincronização deu certo (milissegundos); null em quem ainda não sincronizou depois desta versão. */
    val ultimaEmMs: Long? get() = prefs.getLong("ultima_ms", 0).takeIf { it > 0 }

    /**
     * Identidade da cópia do Drive que este aparelho enviou ou baixou por último: arquivo + conteúdo (md5).
     * Antes comparava só o número de versão, que pode coincidir entre duas cópias diferentes.
     * Instalações antigas (só "base" numérico) não sabem se a cópia é a mesma: tratam como conflito (vale a mais recente).
     */
    private val versaoBase: String? get() = prefs.getString("base_id", null) ?: if (prefs.contains("base")) "antiga" else null
    private fun identidade(a: DriveApi.Arquivo) = "${a.id}:${a.md5 ?: a.versao}"

    /** Para conferir nos Ajustes: conta Google e cópia do Drive vistas na última sincronização. */
    val diagnostico: String? get() = prefs.getString("diagnostico", null)
    private val geracao: Long get() = prefs.getLong("geracao", 0)

    /**
     * Nunca sincronizou conta como mudança local: no primeiro contato com uma cópia do Drive, você decide.
     * Compara o conteúdo (assinatura) com o último enviado ou recebido, então escrever o mesmo valor não conta como mudança.
     * Ler no IO: lê o banco.
     */
    val mudouAqui: Boolean get() {
        if (versaoBase == null) return true
        val sincronizada = prefs.getString("assinatura", null)
            ?: return geracao != prefs.getLong("geracao_enviada", -1) // instalações antigas, até a próxima sincronização
        return backup.assinatura() != sincronizada
    }

    /** Chamado a cada escrita no banco. */
    fun marcarMudanca() {
        val agora = System.currentTimeMillis()
        // O aviso do Room chega logo depois de aplicar dados do Drive: isso não é mudança feita aqui.
        val e = prefs.edit().putLong("geracao", geracao + 1)
        if (agora - aplicadoEm > 3_000) e.putLong("mudanca_em", agora)
        e.apply()
    }
    @Volatile private var aplicadoEm = 0L

    /** [escolha] força o lado: USAR_DRIVE traz a cópia do Drive, MANTER_ESTE envia este aparelho (a outra versão fica guardada). */
    suspend fun sincronizar(token: String, escolha: Escolha? = null): Resultado = trava.withLock {
        withContext(Dispatchers.IO) {
            val api = DriveApi(token)
            val copias = api.buscarTodos(ARQUIVO)
            val remoto = copias.firstOrNull()
            val fmt = DateTimeFormatter.ofPattern("dd/MM HH:mm")
            prefs.edit().putString("diagnostico", "Conta: ${conta(api)}\n" + (remoto?.let {
                "Cópia no Drive: gravada em " + java.time.Instant.ofEpochMilli(it.modificado).atZone(java.time.ZoneId.systemDefault()).format(fmt) +
                    (if (copias.size > 1) " (há ${copias.size} cópias, vale a mais recente)" else "")
            } ?: "Nenhuma cópia no Drive")).apply()
            if (remoto != null && versaoBase == null && escolha == null && backup.temDados()) return@withContext Resultado.PERGUNTAR
            var acao = DecisaoSync.decidir(remoto?.let(::identidade), versaoBase, mudouAqui)
            if (remoto != null && (escolha != null || versaoBase == "antiga")) acao = Acao.CONFLITO
            if (acao == Acao.CONFLITO) {
                val escolha = escolha ?: if (DecisaoSync.driveVence(remoto!!.modificado, prefs.getLong("mudanca_em", 0))) Escolha.USAR_DRIVE else Escolha.MANTER_ESTE
                // Guarda a versão que vai ser descartada antes de qualquer troca.
                val carimbo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                if (escolha == Escolha.MANTER_ESTE) {
                    api.baixar(remoto!!.id, File(ctx.filesDir, "conflito-drive-$carimbo.db"))
                    acao = Acao.ENVIAR
                } else {
                    backup.arquivoAtual().copyTo(File(ctx.filesDir, "conflito-aparelho-$carimbo.db"), overwrite = true)
                    acao = Acao.BAIXAR
                }
            }
            val resultado = when (acao) {
                Acao.NADA -> { marcarHora(); Resultado.NADA }
                Acao.CONFLITO -> error("conflito já resolvido acima")
                Acao.ENVIAR -> {
                    VersoesSync.guardarSePreciso(ctx, backup)
                    val g = geracao
                    val copia = File(ctx.cacheDir, "envio.db")
                    val assinatura = backup.assinatura()
                    backup.arquivoAtual().copyTo(copia, overwrite = true)
                    val novo = if (remoto == null) api.criar(ARQUIVO, copia) else api.atualizar(remoto.id, copia)
                    copia.delete()
                    prefs.edit().putString("base_id", identidade(novo)).putLong("geracao_enviada", g).putString("assinatura", assinatura).commit()
                    marcarHora()
                    Resultado.ENVIADO
                }
                Acao.BAIXAR -> {
                    val baixado = File(ctx.cacheDir, "baixado.db")
                    // Cópia que já falhou na conversão: não baixa de novo a cada 20 s (só quando o usuário escolher).
                    if (escolha == null && prefs.getString("falha_id", null) == identidade(remoto!!)) return@withContext Resultado.NADA
                    api.baixar(remoto!!.id, baixado)
                    Backup.validar(baixado)
                    val temp = try { backup.migrar(baixado) } catch (e: Exception) {
                        prefs.edit().putString("falha_id", identidade(remoto)).commit()
                        throw e
                    }
                    VersoesSync.guardar(ctx, backup, "antes de receber do outro aparelho")
                    aplicadoEm = System.currentTimeMillis()
                    if (backup.aplicarAoVivo(temp)) {
                        aplicadoEm = System.currentTimeMillis()
                        temp.delete(); baixado.delete()
                        prefs.edit().putString("base_id", identidade(remoto)).putLong("geracao_enviada", geracao).putString("assinatura", backup.assinatura()).commit()
                        marcarHora()
                        Resultado.ATUALIZADO
                    } else {
                        // Cópia de outra versão do banco: troca o arquivo e reinicia para o Room migrar.
                        prefs.edit().putString("base_id", identidade(remoto)).putLong("geracao_enviada", geracao).remove("assinatura").commit()
                        marcarHora()
                        backup.restaurarArquivo(temp)
                        Resultado.BAIXADO
                    }
                }
            }
            // Arquivos dos anexos: depois de cada troca de dados e uma vez por abertura do app.
            if (resultado != Resultado.BAIXADO && (resultado != Resultado.NADA || !anexosConferidos)) {
                runCatching { sincronizarAnexos(api) }.onSuccess { anexosConferidos = true }
            }
            resultado
        }
    }

    @Volatile private var anexosConferidos = false

    /**
     * Os arquivos dos anexos ficam no Drive como "anexo-<nome>" (o nome é único e o conteúdo não muda).
     * Envia os que só existem aqui e baixa os que o banco cita e faltam aqui.
     * shortcut: arquivo apagado continua no Drive (pode ser citado por um aparelho que ainda não sincronizou).
     */
    private suspend fun sincronizarAnexos(api: DriveApi) {
        val usados = (ctx.applicationContext as br.ufes.appufes.AppUfes).banco.extras().nomesDeArquivos().filter { it.isNotBlank() }.toSet()
        if (usados.isEmpty()) return
        val noDrive = api.listar("anexo-", 1000).associate { (id, nome) -> nome.removePrefix("anexo-") to id }
        for (n in usados) runCatching {
            val local = br.ufes.appufes.ui.Anexos.arquivo(ctx, n)
            val remoto = noDrive[n]
            if (local.exists() && remoto == null) api.criar("anexo-$n", local)
            else if (!local.exists() && remoto != null) api.baixar(remoto, local)
        }
    }

    /** Pergunta a conta ao Drive só na primeira vez (ou depois de reconectar). */
    private fun conta(api: DriveApi): String =
        prefs.getString("conta", null) ?: (api.conta()?.also { prefs.edit().putString("conta", it).apply() } ?: "?")

    /** Ao reconectar o Google, a conta pode ser outra. */
    fun esquecerConta() { prefs.edit().remove("conta").apply() }

    private fun marcarHora() {
        prefs.edit().putString("ultima", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))).putLong("ultima_ms", System.currentTimeMillis()).commit()
    }

    companion object { const val ARQUIVO = "ufes.db" }
}
