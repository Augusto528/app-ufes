package br.ufes.appufes.dominio

object Versao {
    /** "v1.2.3" ou "v1.2.3-beta4" → [1, 2, 3]; o sufixo é ignorado. */
    private fun numeros(v: String) = v.removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    fun maisNova(remota: String, local: String): Boolean {
        val a = numeros(remota)
        val b = numeros(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }
}
