package br.ufes.appufes

import android.app.Application
import br.ufes.appufes.data.Backup
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Agenda
import br.ufes.appufes.data.Sincronizador
import br.ufes.appufes.ui.ContaGoogle
import br.ufes.appufes.ui.SyncUi
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.InvalidationTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppUfes : Application() {
    val banco: BancoApp by lazy {
        BancoApp.abrirSeguro(this).also { db ->
            db.invalidationTracker.addObserver(object : InvalidationTracker.Observer(TABELAS) {
                override fun onInvalidated(tables: Set<String>) {
                    sincronizador.marcarMudanca(); Agenda.marcarMudanca(this@AppUfes)
                    if (aberto) { envio?.cancel(); envio = fundo.launch { delay(ESPERA_ENVIO); SyncUi.automatica(this@AppUfes) } }
                }
            })
        }
    }
    val backup: Backup by lazy { Backup(this) { banco } }
    val sincronizador: Sincronizador by lazy { Sincronizador(this, backup) }
    private val fundo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var aberto = false
    private var envio: Job? = null
    private var conferencia: Job? = null

    override fun onCreate() {
        super.onCreate()
        br.ufes.appufes.data.Cursos.carregar(this)
        br.ufes.appufes.data.CalendarioSite.carregar(this)
        fundo.launch { runCatching { br.ufes.appufes.data.CalendarioSite.atualizar(this@AppUfes) } }
        runCatching { br.ufes.appufes.data.TrabalhoLembretes.agendar(this) }
        runCatching { br.ufes.appufes.data.BackupDrive.agendar(this) }
        // Com o app na tela: confere o Drive agora e a cada CONFERIR ms (pega o que o outro aparelho mudou).
        // Ao sair do app (ir para outra tela do celular): envia as mudanças e atualiza a agenda.
        runCatching { ProcessLifecycleOwner.get() }.getOrNull()?.lifecycle?.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                aberto = true
                conferencia?.cancel()
                conferencia = fundo.launch {
                    while (isActive) { runCatching { SyncUi.automatica(this@AppUfes) }; delay(CONFERIR) }
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                aberto = false
                conferencia?.cancel()
                envio?.cancel()
                fundo.launch {
                    // shortcut: roda no processo do app ao sair; se o sistema matar o app antes, fica para a próxima abertura.
                    if (sincronizador.ativo && sincronizador.mudouAqui) {
                        runCatching { ContaGoogle.tokenSilencioso(this@AppUfes)?.let { sincronizador.sincronizar(it) } }
                    }
                    runCatching { Agenda.atualizarSePreciso(this@AppUfes, banco) }
                    runCatching { br.ufes.appufes.ui.WidgetResumo.atualizarTodos(this@AppUfes) }
                    runCatching { br.ufes.appufes.ui.WidgetUfes.atualizarTodos(this@AppUfes) }
                }
            }
        })
    }

    companion object {
        private const val CONFERIR = 20_000L // uma consulta leve ao Drive (só a versão do arquivo)
        private const val ESPERA_ENVIO = 3_000L // junta várias edições seguidas num envio só
        private val TABELAS = arrayOf("semestre", "disciplina", "avaliacao", "horario", "aula", "feriado", "concluida", "plano_ensino", "plano_matricula", "atividade_complementar", "anotacao", "contato", "categoria", "ponto_extra", "oferta", "anexo_arquivo", "professor")
    }
}
