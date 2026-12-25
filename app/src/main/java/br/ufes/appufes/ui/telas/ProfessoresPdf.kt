package br.ufes.appufes.ui.telas

/** Um professor na lista em PDF. */
class LinhaProfessor(val nome: String, val departamento: String, val materias: List<String>, val emails: List<String>, val observacoes: String)

/** Página A4 em pontos (595 × 842), com o y contado do topo. O celular desenha com o PdfDocument; o PC, com o PDFBox. */
interface FolhaPdf {
    fun novaPagina()
    fun texto(t: String, x: Float, y: Float, negrito: Boolean, tamanho: Float)
    fun largura(t: String, negrito: Boolean, tamanho: Float): Float
    fun risco(y: Float)
}

/** Tabela com nome e departamento, matérias, e-mails e observações. Texto comprido quebra dentro da coluna. */
fun desenharProfessores(folha: FolhaPdf, linhas: List<LinhaProfessor>, hoje: String) {
    val x = listOf(40f, 180f, 310f, 440f)
    val largura = listOf(130f, 120f, 120f, 115f)
    val tam = 9f
    val alto = 12f
    var y = 0f
    fun cabecalho() {
        listOf("Professor", "Matérias", "E-mail", "Observações").forEachIndexed { i, t -> folha.texto(t, x[i], y, true, tam) }
        folha.risco(y + 5f); y += 18f
    }
    folha.novaPagina(); y = 50f
    folha.texto("Professores", 40f, y, true, 16f); y += 18f
    folha.texto("${linhas.size} ${if (linhas.size == 1) "professor" else "professores"} · gerado pelo app em $hoje", 40f, y, false, 10f); y += 26f
    cabecalho()
    for (l in linhas) {
        fun quebrar(ts: List<String>, i: Int, negrito: Boolean = false) = ts.flatMap { quebrarTexto(it, largura[i]) { t -> folha.largura(t, negrito, tam) } }
        val nome = quebrar(listOf(l.nome), 0, true)
        val colunas = listOf(
            nome.map { it to true } + quebrar(listOf(l.departamento), 0).map { it to false },
            quebrar(l.materias, 1).map { it to false }, quebrar(l.emails, 2).map { it to false }, quebrar(l.observacoes.lines(), 3).map { it to false },
        )
        // Cada professor fica inteiro numa página; um texto maior que a página continua na seguinte.
        val n = colunas.maxOf { it.size }
        if (y + n * alto > 800f && y > 80f) { folha.novaPagina(); y = 50f; cabecalho() }
        for (k in 0 until n) {
            if (y > 800f) { folha.novaPagina(); y = 50f; cabecalho() }
            colunas.forEachIndexed { i, c -> c.getOrNull(k)?.let { (t, negrito) -> folha.texto(t, x[i], y, negrito, tam) } }
            y += alto
        }
        folha.risco(y - 6f); y += 8f
    }
}

/** Quebra em linhas que cabem em [maximo]; palavra maior que a linha (um e-mail comprido) é cortada em pedaços. */
internal fun quebrarTexto(texto: String, maximo: Float, largura: (String) -> Float): List<String> {
    val linhas = mutableListOf<String>()
    var atual = ""
    for (palavra in texto.split(' ').filter { it.isNotEmpty() }) {
        var resto = palavra
        val junto = if (atual.isEmpty()) resto else "$atual $resto"
        if (largura(junto) <= maximo) { atual = junto; continue }
        if (atual.isNotEmpty()) linhas += atual
        while (resto.length > 1 && largura(resto) > maximo) {
            val n = (resto.length - 1 downTo 1).firstOrNull { largura(resto.take(it)) <= maximo } ?: 1
            linhas += resto.take(n); resto = resto.drop(n)
        }
        atual = resto
    }
    if (atual.isNotEmpty()) linhas += atual
    return linhas
}
