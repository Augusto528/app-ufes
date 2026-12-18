package br.ufes.appufes.dominio

/**
 * Atividades complementares do curso escolhido (CatalogoCurso.atual). Padrão: PPC 2022 de Engenharia Elétrica (Res. CEPE 46/2021: 165 h).
 * Tabela e limite de 120 h por eixo: "Atividades Complementares no PPC 2022", Coordenação do curso,
 * engenhariaeletrica.ufes.br. O documento não diz se a CH da tabela é por ocorrência ou teto: o app só a mostra.
 */
object AtividadesComplementares {
    val MINIMO get() = CatalogoCurso.atual.horasComplementares
    val MAXIMO_EIXO get() = CatalogoCurso.atual.maximoPorEixo

    enum class Eixo(val rotulo: String) { ENSINO("Ensino"), PESQUISA("Pesquisa"), EXTENSAO("Extensão"), OUTROS("Outros") }

    data class Tipo(val codigo: String, val nome: String, val ch: Int, val eixo: Eixo)

    val tipos get() = CatalogoCurso.atual.complementares

    val TIPOS_EE = listOf(
        Tipo("ATV03056", "Ouvinte em eventos ou palestras da área", 15, Eixo.ENSINO),
        Tipo("ATV03057", "Curso de atualização da área", 20, Eixo.ENSINO),
        Tipo("ATV03058", "Ouvinte: Direitos Humanos, Relações Étnico-Raciais ou Meio Ambiente", 5, Eixo.ENSINO),
        Tipo("ATV03059", "Curso: Direitos Humanos, Relações Étnico-Raciais ou Meio Ambiente", 10, Eixo.ENSINO),
        Tipo("ATV03060", "Ouvinte em defesa de TCC, mestrado ou doutorado da área", 1, Eixo.ENSINO),
        Tipo("ATV03061", "Iniciação científica em projeto registrado", 75, Eixo.PESQUISA),
        Tipo("ATV03062", "Monitoria", 45, Eixo.ENSINO),
        Tipo("ATV03063", "Apoio técnico à manutenção de infraestrutura", 20, Eixo.OUTROS),
        Tipo("ATV03064", "Disciplina eletiva", 60, Eixo.ENSINO),
        Tipo("ATV03065", "Publicação em anais de evento da área", 10, Eixo.PESQUISA),
        Tipo("ATV03066", "Programa ou projeto de extensão (PROEX)", 75, Eixo.EXTENSAO),
        Tipo("ATV03067", "Organização de evento vinculado à Ufes", 20, Eixo.EXTENSAO),
        Tipo("ATV03068", "PET, diretório/centro acadêmico, empresa júnior, Crea-Jr, AIESEC ou similar", 10, Eixo.OUTROS),
        Tipo("ATV03069", "Representação discente em departamento, colegiado ou conselho", 10, Eixo.OUTROS),
        Tipo("ATV03070", "Visita técnica com professor da Ufes", 4, Eixo.ENSINO),
        Tipo("ATV03071", "Exame de proficiência em língua estrangeira", 60, Eixo.ENSINO),
        Tipo("ATV03072", "Curso de língua estrangeira", 45, Eixo.ENSINO),
        Tipo("ATV03073", "Esporte representando a Ufes", 60, Eixo.EXTENSAO),
        Tipo("ATV03074", "Atividade cultural ou artística da Ufes", 60, Eixo.EXTENSAO),
        Tipo("ATV03075", "Certificação profissional aprovada pelo Colegiado", 30, Eixo.ENSINO),
    )

    fun tipo(codigo: String): Tipo? = tipos.firstOrNull { it.codigo == codigo }

    data class PorEixo(val eixo: Eixo, val registradas: Int, val contam: Int)
    /** [semTipo] = horas sem tipo do PPC: ficam fora da conta até você escolher o tipo. */
    data class Resumo(val eixos: List<PorEixo>, val contam: Int, val faltam: Int, val semTipo: Int)

    /** [atividades] = pares (código do tipo ou texto livre, horas). */
    fun resumo(atividades: List<Pair<String, Int>>): Resumo {
        val eixos = Eixo.entries.map { e ->
            val h = atividades.filter { tipo(it.first)?.eixo == e }.sumOf { it.second }
            PorEixo(e, h, minOf(h, MAXIMO_EIXO))
        }
        val contam = eixos.sumOf { it.contam }
        return Resumo(eixos, contam, maxOf(0, MINIMO - contam), atividades.filter { tipo(it.first) == null }.sumOf { it.second })
    }
}
