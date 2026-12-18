package br.ufes.appufes.dominio

/**
 * Montador do próximo semestre: cruza a oferta (PDF do colegiado) com a matriz e o que você já fez.
 * [concluidas]: nomes da matriz aprovados. [provaveis]: em curso com chance alta ou quase garantida (contam como feitas
 * quando [contarProvaveis]). [cursando]: todas em curso (inclui as prováveis).
 */
object Matricula {
    enum class Status(val rotulo: String) {
        LIBERADA("Liberada"), SE_PASSAR("Depende do semestre atual"), TRAVADA("Travada"),
        SEM_REGRAS("Fora da matriz do app"), CURSANDO("Cursando agora"), FEITA("Já cursada"),
    }

    data class Item(
        val disciplina: LeitorOferta.Disciplina,
        val matriz: CatalogoCurso.Item?,
        val status: Status,
        /** Pré-requisitos que faltam e não estão em curso. */
        val faltam: List<String>,
        /** Pré-requisitos em curso que ainda não contam como feitos. */
        val dependeDe: List<String>,
        /** Co-requisitos ainda não feitos: precisam ser cursados junto. */
        val coPendentes: List<String>,
    ) {
        val nome get() = matriz?.nome ?: LeitorOferta.nomeLegivel(disciplina.nome)
        val creditos get() = matriz?.creditos
    }

    fun avaliar(
        oferta: List<LeitorOferta.Disciplina>, concluidas: Set<String>, cursando: Set<String>, provaveis: Set<String>, contarProvaveis: Boolean,
    ): List<Item> {
        val feitas = if (contarProvaveis) concluidas + provaveis else concluidas
        return oferta.map { d ->
            val m = CatalogoCurso.buscar(d.codigo, d.nome)
            if (m == null) return@map Item(d, null, Status.SEM_REGRAS, emptyList(), emptyList(), emptyList())
            val faltam = m.preRequisitos.filter { it !in feitas && it !in cursando }
            val depende = m.preRequisitos.filter { it !in feitas && it in cursando }
            val status = when {
                m.nome in feitas -> Status.FEITA
                m.nome in cursando -> Status.CURSANDO
                faltam.isNotEmpty() -> Status.TRAVADA
                depende.isNotEmpty() -> Status.SE_PASSAR
                else -> Status.LIBERADA
            }
            Item(d, m, status, faltam, depende, m.coRequisitos.filter { it !in feitas })
        }
    }
}
