package br.ufes.appufes.dominio

/** O que fazer numa sincronização com a cópia do Drive. Regra pura, sem rede. */
object DecisaoSync {
    enum class Acao { NADA, ENVIAR, BAIXAR, CONFLITO }

    /**
     * [versaoRemota]: identidade da cópia no Drive (arquivo + conteúdo; nulo = ainda não existe).
     * [versaoBase]: a mesma identidade da cópia que este aparelho enviou ou baixou por último (nulo = nunca sincronizou).
     * [mudouAqui]: houve mudança local desde a última sincronização.
     * Se os dois lados mudaram é conflito, resolvido por [driveVence].
     */
    fun decidir(versaoRemota: String?, versaoBase: String?, mudouAqui: Boolean): Acao = when {
        versaoRemota == null -> if (mudouAqui || versaoBase == null) Acao.ENVIAR else Acao.NADA
        versaoRemota == versaoBase -> if (mudouAqui) Acao.ENVIAR else Acao.NADA
        mudouAqui -> Acao.CONFLITO
        else -> Acao.BAIXAR
    }

    /** Conflito sem perguntar: vale a mudança mais recente. Empate fica com a do Drive (o outro aparelho já a vê). */
    fun driveVence(modificadoDrive: Long, mudancaLocal: Long): Boolean = modificadoDrive >= mudancaLocal
}
