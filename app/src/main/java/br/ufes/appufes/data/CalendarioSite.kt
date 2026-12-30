package br.ufes.appufes.data

import android.content.Context
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.CalendarioUfes.Evento
import br.ufes.appufes.dominio.CalendarioUfes.Tipo
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * Calendário acadêmico atualizável pelo site: calendario.json em augusto528.github.io.
 * O app baixa o arquivo (no máximo uma vez por dia), confere e guarda uma cópia; sem internet ou com arquivo estragado,
 * usa a cópia salva e, sem ela, as datas que vêm no app. Formato em cursos/LEIA-ME.md do site (seção calendário).
 */
object CalendarioSite {
    const val URL_SITE = "https://augusto528.github.io/calendario.json"
    const val FORMATO = 1
    private const val UM_DIA = 86_400_000L
    private fun arquivo(ctx: Context) = File(ctx.filesDir, "calendario.json")

    /** Lê e confere o texto; devolve eventos e semestres, ou lança erro se estiver errado. */
    fun ler(texto: String): Pair<List<Evento>, Map<String, Pair<LocalDate, LocalDate>>> {
        val j = JSONObject(texto)
        require(j.optInt("formato", 1) <= FORMATO) { "Atualize o app para ler o calendário novo." }
        val eventos = j.getJSONArray("eventos").let { a ->
            List(a.length()) { i ->
                val e = a.getJSONObject(i)
                val ini = LocalDate.parse(e.getString("inicio"))
                val fim = LocalDate.parse(e.optString("fim", e.getString("inicio")))
                require(fim >= ini) { "Evento com fim antes do início: ${e.getString("nome")}" }
                Evento(ini, fim, e.getString("nome"), Tipo.valueOf(e.getString("tipo")), e.optString("fonte"))
            }
        }
        require(eventos.isNotEmpty()) { "Calendário vazio." }
        val semestres = j.optJSONArray("semestres")?.let { a ->
            (0 until a.length()).associate { i ->
                val s = a.getJSONObject(i)
                s.getString("nome") to (LocalDate.parse(s.getString("inicio")) to LocalDate.parse(s.getString("fim")))
            }
        } ?: emptyMap()
        return eventos to semestres
    }

    /** Ao abrir o app: usa a cópia salva, se houver e estiver certa. */
    fun carregar(ctx: Context) {
        val f = arquivo(ctx)
        if (!f.exists()) return
        runCatching { ler(f.readText()) }.onSuccess { (e, s) -> CalendarioUfes.usar(e, s) }
    }

    /** Rede: baixa o calendário do site se faz mais de um dia que tentou. Devolve true se passou a valer um calendário diferente. */
    fun atualizar(ctx: Context, forcar: Boolean = false): Boolean {
        val prefs = ctx.getSharedPreferences("calendario", Context.MODE_PRIVATE)
        val agora = System.currentTimeMillis()
        if (!forcar && agora - prefs.getLong("tentou", 0) < UM_DIA) return false
        prefs.edit().putLong("tentou", agora).apply()
        val texto = baixar()
        val (e, s) = ler(texto) // confere antes de gravar
        val mudou = runCatching { arquivo(ctx).readText() }.getOrNull() != texto
        arquivo(ctx).writeText(texto)
        CalendarioUfes.usar(e, s)
        return mudou
    }

    private fun baixar(): String {
        val c = URL(URL_SITE).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000; c.useCaches = false
        try {
            if (c.responseCode != 200) error("O site respondeu ${c.responseCode}.")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }
}
