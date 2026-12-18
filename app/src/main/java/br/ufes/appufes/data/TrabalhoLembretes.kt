package br.ufes.appufes.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.ufes.appufes.AppUfes
import br.ufes.appufes.MainActivity
import br.ufes.appufes.R
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.Lembretes
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Confere algumas vezes por dia as avaliações com data e avisa 3 dias e 1 dia antes. Offline. */
class TrabalhoLembretes(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = ctx.getSharedPreferences("lembretes", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("ativo", true)) return Result.success()
        val banco = (ctx as AppUfes).banco
        val s = banco.semestres().atual().first()
        val avaliacoes = if (s == null) emptyList() else banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada }.flatMap { d ->
            banco.avaliacoes().listaDaDisciplina(d.id).mapNotNull { a -> a.data?.let { Lembretes.Avaliacao(a.id, a.nome, d.nome, it, a.nota != null) } }
        }
        val ja = prefs.getStringSet("avisados", emptySet())!!
        val hoje = LocalDate.now()
        val avisos = Lembretes.devidos(hoje, avaliacoes, ja) +
            CalendarioUfes.avisosDoDia(hoje).filter { it.first !in ja }.map { (chave, titulo) -> Lembretes.Aviso(chave, titulo, "Calendário acadêmico da UFES") } +
            listOfNotNull(Lembretes.semanaDeProvas(hoje, avaliacoes, ja), resumoDomingo(ctx, hoje, avaliacoes, ja), estudo(ctx, hoje, ja))
        if (avisos.isEmpty()) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        criarCanal(ctx)
        val abrir = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        avisos.forEach { a ->
            val n = NotificationCompat.Builder(ctx, CANAL).setSmallIcon(R.drawable.ic_launcher_frente)
                .setContentTitle(a.titulo).setContentText(a.texto).setContentIntent(abrir).setAutoCancel(true).build()
            runCatching { NotificationManagerCompat.from(ctx).notify(a.chave.hashCode(), n) }
        }
        prefs.edit().putStringSet("avisados", ja + avisos.map { it.chave }).apply()
        return Result.success()
    }

    /** Agenda de estudo: só de manhã em diante (o trabalho roda a cada 6 h). */
    private suspend fun estudo(ctx: Context, hoje: LocalDate, ja: Set<String>): Lembretes.Aviso? {
        if (!DadosEstudo.avisos(ctx) || java.time.LocalTime.now().hour < 7) return null
        return Lembretes.estudoDoDia(hoje, DadosEstudo.plano(ctx, (ctx as AppUfes).banco, hoje).blocos, ja)
    }

    private suspend fun resumoDomingo(ctx: Context, hoje: LocalDate, avaliacoes: List<Lembretes.Avaliacao>, ja: Set<String>): Lembretes.Aviso? {
        if (hoje.dayOfWeek != java.time.DayOfWeek.SUNDAY || java.time.LocalTime.now().hour < 12) return null
        val banco = (ctx as AppUfes).banco
        val s = banco.semestres().atual().first() ?: return null
        val materias = banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada && it.cargaHoraria > 0 }
        val aulas = banco.frequencia().aulasDoSemestre(s.id).first()
        val semana = aulas.count { it.estado == br.ufes.appufes.dominio.EstadoAula.PREVISTA && it.data.isAfter(hoje) && !it.data.isAfter(hoje.plusDays(7)) }
        val agora = java.time.LocalDateTime.now()
        val folga = materias.mapNotNull { d ->
            val dela = aulas.filter { it.disciplinaId == d.id }
            if (dela.isEmpty()) null
            else d.nome to br.ufes.appufes.dominio.MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora).faltasRestantes
        }.minByOrNull { it.second }
        return Lembretes.resumoDomingo(hoje, avaliacoes, semana, folga, ja)
    }

    companion object {
        private const val CANAL = "avaliacoes"

        fun agendar(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "lembretes", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<TrabalhoLembretes>(6, TimeUnit.HOURS).build(),
            )
        }

        fun ativo(ctx: Context) = ctx.getSharedPreferences("lembretes", Context.MODE_PRIVATE).getBoolean("ativo", true)
        fun mudar(ctx: Context, ativo: Boolean) { ctx.getSharedPreferences("lembretes", Context.MODE_PRIVATE).edit().putBoolean("ativo", ativo).apply() }

        private fun criarCanal(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CANAL, "Avaliações", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
