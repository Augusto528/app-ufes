package br.ufes.appufes.data

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Histórico de versões da sincronização: cópias do banco guardadas no aparelho antes de receber dados do outro aparelho
 * e, no máximo uma por hora, antes de enviar. Nos Ajustes dá para voltar a qualquer uma.
 */
object VersoesSync {
    data class Versao(val arquivo: File, val quando: LocalDateTime, val motivo: String)

    private const val MAXIMO = 20
    private const val INTERVALO_MS = 60 * 60 * 1000L
    private val CARIMBO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    private fun pasta(ctx: Context) = File(ctx.filesDir, "versoes").apply { mkdirs() }

    fun guardar(ctx: Context, backup: Backup, motivo: String) {
        val nome = LocalDateTime.now().format(CARIMBO) + "_" + motivo.replace(Regex("[^\\p{L}\\p{N} ]"), "") + ".db"
        backup.arquivoAtual().copyTo(File(pasta(ctx), nome), overwrite = true)
        ctx.getSharedPreferences("sync", Context.MODE_PRIVATE).edit().putLong("versao_em", System.currentTimeMillis()).apply()
        pasta(ctx).listFiles { f -> f.name.endsWith(".db") }.orEmpty().sortedByDescending { it.name }.drop(MAXIMO).forEach { it.delete() }
    }

    fun guardarSePreciso(ctx: Context, backup: Backup) {
        val ultima = ctx.getSharedPreferences("sync", Context.MODE_PRIVATE).getLong("versao_em", 0)
        if (System.currentTimeMillis() - ultima >= INTERVALO_MS) guardar(ctx, backup, "este aparelho")
    }

    /** Versões guardadas, a mais nova primeiro (inclui as cópias de conflito antigas). */
    fun listar(ctx: Context): List<Versao> {
        val daPasta = pasta(ctx).listFiles { f -> f.name.endsWith(".db") }.orEmpty().mapNotNull { f -> ler(f.name)?.let { (q, m) -> Versao(f, q, m) } }
        val conflitos = ctx.filesDir.listFiles { f -> f.name.startsWith("conflito-") && f.name.endsWith(".db") }.orEmpty().mapNotNull { f ->
            val m = Regex("""conflito-(aparelho|drive)-(\d{8}-\d{6})\.db""").find(f.name) ?: return@mapNotNull null
            Versao(f, LocalDateTime.parse(m.groupValues[2], CARIMBO), if (m.groupValues[1] == "drive") "do Drive, descartada num conflito" else "deste aparelho, descartada num conflito")
        }
        return (daPasta + conflitos).sortedByDescending { it.quando }
    }

    /** "20261217-121000_motivo.db" -> (data, motivo). */
    fun ler(nome: String): Pair<LocalDateTime, String>? {
        val m = Regex("""^(\d{8}-\d{6})_(.*)\.db$""").find(nome) ?: return null
        return runCatching { LocalDateTime.parse(m.groupValues[1], CARIMBO) }.getOrNull()?.let { it to m.groupValues[2] }
    }
}
