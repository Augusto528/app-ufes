package br.ufes.appufes.dominio

/**
 * Simula os semestres que faltam até a formatura, pela matriz do PPC 2022.
 * Supõe que você passa no que está cursando e que toda matéria é oferecida todo semestre.
 * A cada semestre, entram as obrigatórias liberadas (pré-requisitos feitos), do período mais baixo para o mais alto,
 * até o limite de horas; o que sobra de espaço vai para optativas (o PPC pede 240 h de optativas).
 */
object PlanoFormatura {
    /** PPC 2022 da Engenharia Elétrica (graduacao.ufes.br): 240 h de optativas, 165 h de atividades complementares. */
    val HORAS_OPTATIVAS get() = CatalogoCurso.atual.horasOptativas
    val HORAS_COMPLEMENTARES get() = CatalogoCurso.atual.horasComplementares
    const val HORAS_OPTATIVA_TIPICA = 60

    data class Semestre(val nome: String, val obrigatorias: List<CatalogoCurso.Item>, val horasOptativas: Int) {
        val horas get() = obrigatorias.sumOf { it.cargaHoraria } + horasOptativas
        val creditos get() = obrigatorias.sumOf { it.creditos }
    }

    data class Resultado(
        val semestres: List<Semestre>,
        /** Último semestre simulado; nulo se não deu para encaixar tudo. */
        val formatura: String?,
        val horasOptativasFeitas: Int,
        /** Obrigatórias que não couberam em 15 semestres (ex.: pré-requisito que não existe na matriz). */
        val semLugar: List<CatalogoCurso.Item>,
    )

    /**
     * [feitas]: nomes da matriz aprovados. [cursando]: em curso agora (contam como feitas a partir do próximo semestre).
     * [semestreAtual]: "2026/2"; o primeiro simulado é o seguinte. [maxHoras]: limite de carga por semestre.
     */
    fun simular(feitas: Set<String>, cursando: Set<String>, semestreAtual: String?, maxHoras: Int = 450): Resultado {
        val concluidas = (feitas + cursando).toMutableSet()
        val optFeitas = CatalogoCurso.itens.filter { it.optativa && it.nome in concluidas }.sumOf { it.cargaHoraria }
        var optFaltam = (HORAS_OPTATIVAS - optFeitas).coerceAtLeast(0)
        val pendentes = CatalogoCurso.itens.filter { !it.optativa && it.nome !in concluidas }
            .sortedWith(compareBy({ it.periodo ?: 99 }, { it.nome })).toMutableList()
        val semestres = mutableListOf<Semestre>()
        var nome = semestreAtual
        while ((pendentes.isNotEmpty() || optFaltam > 0) && semestres.size < 15) {
            nome = proximo(nome, semestres.size)
            val escolhidas = mutableListOf<CatalogoCurso.Item>()
            var horas = 0
            for (m in pendentes) {
                if (horas + m.cargaHoraria > maxHoras) continue
                if (m.preRequisitos.any { it !in concluidas }) continue
                escolhidas += m; horas += m.cargaHoraria
            }
            // Co-requisito: cursar antes ou junto. Se ficou de fora, a matéria espera.
            escolhidas.removeAll { m -> m.coRequisitos.any { it !in concluidas && escolhidas.none { e -> e.nome == it } } }
            horas = escolhidas.sumOf { it.cargaHoraria }
            var opt = 0
            while (optFaltam - opt > 0 && horas + opt + HORAS_OPTATIVA_TIPICA <= maxHoras) opt += HORAS_OPTATIVA_TIPICA
            opt = opt.coerceAtMost(optFaltam.roundUp())
            if (escolhidas.isEmpty() && opt == 0) break
            semestres += Semestre(nome!!, escolhidas, opt)
            concluidas += escolhidas.map { it.nome }
            pendentes.removeAll(escolhidas)
            optFaltam = (optFaltam - opt).coerceAtLeast(0)
        }
        val completo = pendentes.isEmpty() && optFaltam == 0
        return Resultado(semestres, if (completo) semestres.lastOrNull()?.nome ?: semestreAtual else null, optFeitas, pendentes)
    }

    private fun Int.roundUp() = ((this + HORAS_OPTATIVA_TIPICA - 1) / HORAS_OPTATIVA_TIPICA) * HORAS_OPTATIVA_TIPICA

    /** "2026/2" -> "2027/1"; "2027/1" -> "2027/2". Sem semestre reconhecível: "+1", "+2"... */
    fun proximo(nome: String?, indice: Int): String {
        val m = nome?.let { Regex("""^(\d{4})\s*/\s*([12])$""").find(it.trim()) } ?: return "+${indice + 1}"
        val ano = m.groupValues[1].toInt(); val s = m.groupValues[2].toInt()
        return if (s == 1) "$ano/2" else "${ano + 1}/1"
    }
}
