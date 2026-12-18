package br.ufes.appufes.data

import android.content.Context
import br.ufes.appufes.dominio.CatalogoCurso
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Curso escolhido pela pessoa. O arquivo do curso (um por curso e por PPC) fica no site público
 * e é baixado só quando ela escolhe o curso; depois o app funciona sem internet com a cópia salva.
 */
object Cursos {
    const val SITE = "https://augusto528.github.io/cursos/"
    private const val PREFS = "curso"
    private fun arquivo(ctx: Context) = File(ctx.filesDir, "curso.json")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Chamado ao abrir o app: usa a cópia salva do curso; sem ela (ou se estragou), a matriz que vem no app. */
    fun carregar(ctx: Context) {
        CatalogoCurso.atual = runCatching { CursoJson.ler(arquivo(ctx).readText()) }.getOrNull() ?: CatalogoCurso.PADRAO
    }

    /** Já escolheu o curso? Quem usava o app antes da escolha de curso fica com a Engenharia Elétrica. */
    fun escolhido(ctx: Context): Boolean = prefs(ctx).contains("id")

    /** Terminou a tela de boas-vindas (curso escolhido e "Começar a usar"). */
    fun boasVindasFeita(ctx: Context): Boolean = prefs(ctx).getBoolean("boas_vindas", false)
    fun marcarBoasVindas(ctx: Context) = prefs(ctx).edit().putBoolean("boas_vindas", true).apply()

    fun anoEntrada(ctx: Context): Int? = prefs(ctx).getInt("ano", 0).takeIf { it > 0 }

    fun marcarPadrao(ctx: Context) {
        arquivo(ctx).delete()
        CatalogoCurso.atual = CatalogoCurso.PADRAO
        // Mesmo nome do arquivo no site: "Buscar correções" também funciona para a matriz que vem no app.
        prefs(ctx).edit().putString("id", CatalogoCurso.PADRAO.id).putString("arquivo", CatalogoCurso.PADRAO.id + ".json").apply()
    }

    /** Rede: lista de cursos do site. */
    fun indice(): List<CursoJson.Curso> = CursoJson.lerIndice(baixar(SITE + "index.json"))

    /** Rede: baixa o PPC do curso, confere e passa a usar. */
    fun escolher(ctx: Context, ppc: CursoJson.Ppc, anoEntrada: Int) {
        val texto = baixar(SITE + ppc.arquivo)
        val c = CursoJson.ler(texto) // confere antes de gravar
        arquivo(ctx).writeText(texto)
        CatalogoCurso.atual = c
        prefs(ctx).edit().putString("id", c.id).putString("arquivo", ppc.arquivo).putInt("ano", anoEntrada).apply()
    }

    /** Rede: baixa de novo o arquivo do curso escolhido (correções aprovadas pelo revisor). Devolve true se mudou. */
    fun atualizar(ctx: Context): Boolean {
        val nome = prefs(ctx).getString("arquivo", null) ?: return false
        val texto = baixar(SITE + nome)
        if (runCatching { arquivo(ctx).readText() }.getOrNull() == texto) return false
        CatalogoCurso.atual = CursoJson.ler(texto)
        arquivo(ctx).writeText(texto)
        return true
    }

    private fun baixar(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.useCaches = false
        try {
            if (c.responseCode != 200) error("O site respondeu ${c.responseCode}.")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }
}
