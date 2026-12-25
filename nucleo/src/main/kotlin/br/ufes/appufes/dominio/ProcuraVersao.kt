package br.ufes.appufes.dominio

/** Resultado de "Procurar atualizações", nos Ajustes do celular e do PC. */
enum class ProcuraVersao(val texto: String) {
    PARADA("Ver se já saiu uma versão nova"),
    PROCURANDO("Procurando…"),
    EM_DIA("Você já está com a versão mais recente"),
    DISPONIVEL("Há uma versão nova para instalar"),
    PREPARANDO("A versão nova ainda está sendo preparada. Tente de novo daqui a alguns minutos"),
    FALHOU("Não deu para procurar. Confira a internet e tente de novo"),
    VERSAO_DE_TESTE("Esta é uma versão de teste, que não se atualiza por aqui"),
    ;

    companion object {
        /** [remota] nula: a release existe, mas o arquivo deste aparelho ainda não entrou nela. */
        fun comparar(remota: String?, local: String) = when {
            remota == null -> PREPARANDO
            Versao.maisNova(remota, local) -> DISPONIVEL
            else -> EM_DIA
        }
    }
}
