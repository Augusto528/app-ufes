package br.ufes.appufes.dominio

/** Busca sem acento, maiúscula ou pontuação: todas as palavras digitadas precisam aparecer em algum dos textos. */
object Busca {
    fun combina(consulta: String, vararg textos: String?): Boolean {
        val palavras = CatalogoCurso.chave(consulta).split(' ').filter { it.isNotEmpty() }
        if (palavras.isEmpty()) return false
        val alvo = CatalogoCurso.chave(textos.filterNotNull().joinToString(" "))
        return palavras.all { it in alvo }
    }
}
