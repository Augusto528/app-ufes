package br.ufes.appufes.data

import br.ufes.appufes.dominio.AtividadesComplementares
import br.ufes.appufes.dominio.CatalogoCurso
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lê e escreve os arquivos de curso do site (augusto528.github.io/cursos/).
 * Um arquivo por curso e por PPC; o índice lista os cursos. Formato descrito em cursos/LEIA-ME.md do site.
 */
object CursoJson {
    const val FORMATO = 1

    /** Um curso no índice, com os PPCs que já têm arquivo. */
    data class Curso(val id: String, val nome: String, val campus: String, val ppcs: List<Ppc>)
    /** [desde] = primeiro ano de entrada que segue este PPC. */
    data class Ppc(val ppc: String, val arquivo: String, val desde: Int)

    fun lerIndice(texto: String): List<Curso> {
        val j = JSONObject(texto)
        require(j.optInt("formato", 1) <= FORMATO) { "Atualize o app para ver os cursos novos." }
        return objetos(j.getJSONArray("cursos")).map { c ->
            Curso(c.getString("id"), c.getString("curso"), c.optString("campus"),
                objetos(c.getJSONArray("ppcs")).map { Ppc(it.getString("ppc"), it.getString("arquivo"), it.optInt("desde", 0)) })
        }
    }

    /** PPC que vale para quem entrou em [anoEntrada]: o mais novo com "desde" até esse ano; se nenhum, o mais antigo. */
    fun ppcDoAno(curso: Curso, anoEntrada: Int): Ppc? =
        curso.ppcs.filter { it.desde <= anoEntrada }.maxByOrNull { it.desde } ?: curso.ppcs.minByOrNull { it.desde }

    fun ler(texto: String): CatalogoCurso.Catalogo {
        val j = JSONObject(texto)
        require(j.optInt("formato", 1) <= FORMATO) { "Este curso pede uma versão mais nova do app." }
        val horas = j.getJSONObject("horas")
        val sem = j.optJSONObject("semestres")
        val linhas = j.optJSONObject("linhas")
        return CatalogoCurso.Catalogo(
            id = j.getString("id"), curso = j.getString("curso"), campus = j.optString("campus"), ppc = j.getString("ppc"),
            itens = objetos(j.getJSONArray("disciplinas")).map { d ->
                CatalogoCurso.Item(
                    d.optString("codigo").ifBlank { null }, d.getString("nome"), d.optInt("creditos"), d.getInt("ch"),
                    d.optInt("periodo", 0).takeIf { it > 0 }, d.optBoolean("optativa"),
                    textos(d.optJSONArray("linhas")).joinToString(","),
                    textos(d.optJSONArray("pre")).joinToString("|"),
                    textos(d.optJSONArray("co")).joinToString("|"),
                )
            },
            linhas = linkedMapOf<String, String>().apply { linhas?.keys()?.forEach { put(it, linhas.getString(it)) } },
            horasOptativas = horas.optInt("optativas"), horasComplementares = horas.optInt("complementares"),
            maximoPorEixo = horas.optInt("maximoPorEixo", horas.optInt("complementares")),
            complementares = objetos(j.optJSONArray("complementares") ?: JSONArray()).mapNotNull { t ->
                val eixo = AtividadesComplementares.Eixo.entries.firstOrNull { it.name == t.optString("eixo") } ?: return@mapNotNull null
                AtividadesComplementares.Tipo(t.getString("codigo"), t.getString("nome"), t.optInt("ch"), eixo)
            },
            semestresMin = sem?.optInt("minimo") ?: 0, semestresMax = sem?.optInt("maximo") ?: 0,
            fonte = j.optString("fonte"),
            revisor = j.optString("revisor").ifBlank { null }, conferidoEm = j.optString("conferidoEm").ifBlank { null },
        ).also { c ->
            require(c.itens.isNotEmpty()) { "Arquivo do curso sem disciplinas." }
            val nomes = c.itens.map { it.nome }.toSet()
            val soltos = c.itens.flatMap { it.preRequisitos + it.coRequisitos }.filter { it !in nomes }
            require(soltos.isEmpty()) { "Pré-requisito que não está na lista: ${soltos.first()}" }
        }
    }

    fun escrever(c: CatalogoCurso.Catalogo): String = JSONObject().apply {
        put("formato", FORMATO); put("id", c.id); put("curso", c.curso); put("campus", c.campus); put("ppc", c.ppc)
        put("fonte", c.fonte); put("revisor", c.revisor ?: ""); put("conferidoEm", c.conferidoEm ?: "")
        put("horas", JSONObject().put("optativas", c.horasOptativas).put("complementares", c.horasComplementares).put("maximoPorEixo", c.maximoPorEixo))
        put("semestres", JSONObject().put("minimo", c.semestresMin).put("maximo", c.semestresMax))
        put("linhas", JSONObject().apply { c.linhas.forEach { (k, v) -> put(k, v) } })
        put("disciplinas", JSONArray(c.itens.map { i ->
            JSONObject().put("codigo", i.codigo ?: "").put("nome", i.nome).put("creditos", i.creditos).put("ch", i.cargaHoraria)
                .put("periodo", i.periodo ?: 0).put("optativa", i.optativa)
                .put("linhas", JSONArray(i.siglasLinhas)).put("pre", JSONArray(i.preRequisitos)).put("co", JSONArray(i.coRequisitos))
        }))
        put("complementares", JSONArray(c.complementares.map { t ->
            JSONObject().put("codigo", t.codigo).put("nome", t.nome).put("ch", t.ch).put("eixo", t.eixo.name)
        }))
    }.toString(1)

    private fun objetos(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
    private fun textos(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
}
