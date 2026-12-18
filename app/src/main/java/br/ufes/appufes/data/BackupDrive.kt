package br.ufes.appufes.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.ufes.appufes.AppUfes
import br.ufes.appufes.ui.ContaGoogle
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Backup automático semanal na pasta oculta do app no Drive, separado da sincronização:
 * guarda as 4 últimas cópias com data ("backup-AAAA-MM-DD.db"), para voltar a uma semana anterior.
 */
object BackupDrive {
    private const val PREFIXO = "backup-"
    private const val GUARDAR = 4
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("backup_drive", Context.MODE_PRIVATE)

    fun ativo(ctx: Context) = prefs(ctx).getBoolean("ativo", false)
    fun ultimo(ctx: Context): String? = prefs(ctx).getString("ultimo", null)

    fun mudar(ctx: Context, ativo: Boolean) {
        prefs(ctx).edit().putBoolean("ativo", ativo).apply()
        agendar(ctx)
    }

    fun agendar(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        if (!ativo(ctx)) { wm.cancelUniqueWork("backup_drive"); return }
        wm.enqueueUniquePeriodicWork(
            "backup_drive", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Trabalho>(7, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build(),
        )
    }

    /** Envia a cópia de hoje (substitui a de hoje, se houver) e apaga as antigas além das 4 últimas. */
    fun fazer(app: AppUfes, token: String) {
        val api = DriveApi(token)
        val nome = "$PREFIXO${LocalDate.now()}.db"
        val copia = File(app.cacheDir, nome)
        app.backup.arquivoAtual().copyTo(copia, overwrite = true)
        try {
            api.listar(nome).forEach { api.apagar(it.first) }
            api.criar(nome, copia)
        } finally { copia.delete() }
        api.listar(PREFIXO).drop(GUARDAR).forEach { api.apagar(it.first) }
        prefs(app).edit().putString("ultimo", LocalDate.now().toString()).apply()
    }

    /** Cópias no Drive, mais novas primeiro: (id, data). */
    fun listar(token: String): List<Pair<String, String>> =
        DriveApi(token).listar(PREFIXO).map { it.first to it.second.removePrefix(PREFIXO).removeSuffix(".db") }

    /** Baixa a cópia [id] e troca o banco por ela (o atual fica guardado). Depois é preciso reiniciar o app. */
    fun restaurar(app: AppUfes, token: String, id: String) {
        val temp = File(app.cacheDir, "restaurar-drive.db")
        DriveApi(token).baixar(id, temp)
        app.backup.restaurarArquivo(temp)
    }

    class Trabalho(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): Result {
            val app = applicationContext as AppUfes
            if (!ativo(app)) return Result.success()
            // Sem autorização guardada não dá para pedir aqui (precisa da tela do Google): tenta de novo na semana seguinte.
            val token = runCatching { ContaGoogle.tokenSilencioso(app) }.getOrNull() ?: return Result.success()
            return runCatching { fazer(app, token) }.fold({ Result.success() }, { Result.retry() })
        }
    }
}
