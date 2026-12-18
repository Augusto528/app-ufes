package br.ufes.appufes.dominio

import java.text.Normalizer

/**
 * Matriz do curso escolhido. [atual] vem do arquivo do curso baixado do site (data/Cursos.kt);
 * sem arquivo, vale [PADRAO]: a matriz da Engenharia Elétrica (UFES), tirada das planilhas do Augusto:
 * obrigatórias de "Controle" (aba Prioridade por período; códigos e pré-requisitos do PPC 2022, graduacao.ufes.br) e optativas de "Optativas" (aba Todas as Optativas).
 * Serve só para preencher o cadastro; o usuário pode mudar tudo na matéria.
 */
object CatalogoCurso {
    /** [linhas]: siglas das linhas de formação das optativas (C, CA, E, SE, T, AD), separadas por vírgula. */
    data class Item(
        val codigo: String?, val nome: String, val creditos: Int, val cargaHoraria: Int, val periodo: Int?, val optativa: Boolean,
        private val linhas: String,
        /** Nomes dos pré-requisitos diretos, separados por "|" (optativas: planilha; obrigatórias: PPC 2022). */
        private val requisitos: String,
        /** Co-requisitos (PPC 2022): cursar antes ou junto. Não travam a matrícula. */
        private val co: String = "",
    ) {
        val siglasLinhas: List<String> get() = linhas.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val preRequisitos: List<String> get() = requisitos.split("|").filter { it.isNotEmpty() }
        val coRequisitos: List<String> get() = co.split("|").filter { it.isNotEmpty() }
    }

    /** Matriz de um curso num PPC. É o que o arquivo JSON do curso descreve (formato em cursos/LEIA-ME.md do site). */
    data class Catalogo(
        val id: String, val curso: String, val campus: String, val ppc: String,
        val itens: List<Item>,
        /** Linhas de formação (ênfases) das optativas: sigla → nome. */
        val linhas: Map<String, String>,
        val horasOptativas: Int, val horasComplementares: Int, val maximoPorEixo: Int,
        val complementares: List<AtividadesComplementares.Tipo>,
        val semestresMin: Int, val semestresMax: Int,
        val fonte: String = "",
        /** Aluno de confiança que confere as correções deste curso. */
        val revisor: String? = null,
        /** Data (AAAA-MM-DD) da última conferência feita por alunos. */
        val conferidoEm: String? = null,
    ) {
        val rotulo get() = "$curso · PPC $ppc"
        val porCodigo by lazy { itens.filter { it.codigo != null }.associateBy { it.codigo!! } }
        val porNome by lazy { itens.associateBy { semEspaco(it.nome) } }
    }

    /** Linhas de formação das optativas da Engenharia Elétrica, como na planilha. */
    private val LINHAS_EE = linkedMapOf(
        "C" to "Computação", "CA" to "Controle e Automação", "E" to "Eletrônica",
        "SE" to "Sistemas de Energia", "T" to "Telecomunicações", "AD" to "Análise de Dados",
    )

    private val ITENS_EE = listOf(
        Item("MAT15925", "Cálculo I", 6, 90, 1, false, "", ""),
        Item("QUI15926", "Química para Engenharia", 4, 60, 1, false, "", ""),
        Item("INF15927", "Programação I", 3, 60, 1, false, "", ""),
        Item("ELE15923", "Introdução à Engenharia Elétrica", 2, 30, 1, false, "", ""),
        Item("QUI15928", "Laboratório de Química para Engenharia", 1, 30, 1, false, "", "", "Química para Engenharia"),
        Item("ELE15924", "Práticas de Laboratório", 1, 30, 1, false, "", ""),
        Item("MAT15931", "Cálculo II", 4, 60, 2, false, "", "Cálculo I"),
        Item("FIS13696", "Física I", 4, 60, 2, false, "", "Cálculo I"),
        Item("STA15932", "Probabilidade e Estatística", 4, 60, 2, false, "", "Cálculo I"),
        Item("MAT15932", "Álgebra Linear", 4, 60, 2, false, "", "", "Cálculo II"),
        Item("INF15933", "Programação Orientada a Objetos", 3, 60, 2, false, "", "Programação I"),
        Item("HID15930", "Fundamentos de Engenharia Ambiental", 2, 45, 2, false, "", ""),
        Item("ELE15929", "Desenho Assistido por Computador", 2, 30, 2, false, "", ""),
        Item("ELE15934", "Circuitos Elétricos I", 4, 75, 3, false, "", "Práticas de Laboratório|Álgebra Linear"),
        Item("MAT15936", "Cálculo III", 4, 60, 3, false, "", "Cálculo II"),
        Item("MAT15937", "Cálculo IV", 4, 60, 3, false, "", "Cálculo II"),
        Item("FIS13735", "Física II", 4, 60, 3, false, "", "Física I"),
        Item("ELE15935", "Circuitos Lógicos", 3, 60, 3, false, "", "Programação I"),
        Item("ELE15938", "Metodologia da Pesquisa Científica", 2, 30, 3, false, "", "Introdução à Engenharia Elétrica"),
        Item("FIS13737", "Física Experimental I", 1, 30, 3, false, "", "Física I"),
        Item("ELE15942", "Sistemas Embarcados I", 5, 90, 4, false, "", "Circuitos Lógicos"),
        Item("ELE15940", "Circuitos Elétricos II", 4, 75, 4, false, "", "Circuitos Elétricos I|Cálculo IV"),
        Item("ELE15941", "Eletromagnetismo I", 4, 60, 4, false, "", "Cálculo III|Circuitos Elétricos I"),
        Item("FIS14461", "Física IV", 4, 60, 4, false, "", "Física II", "Eletromagnetismo I"),
        Item("INF15939", "Algoritmos Numéricos", 3, 60, 4, false, "", "Cálculo IV|Programação Orientada a Objetos|Álgebra Linear"),
        Item("MAT09590", "Introdução às Variáveis Complexas", 2, 30, 4, false, "", "Cálculo III"),
        Item("ELE15946", "Conversão Eletromecânica de Energia", 5, 90, 5, false, "", "Eletromagnetismo I"),
        Item("ELE15943", "Eletrônica Básica I", 5, 90, 5, false, "", "Circuitos Elétricos II"),
        Item("ELE15944", "Eletromagnetismo II", 4, 60, 5, false, "", "Eletromagnetismo I"),
        Item("ELE15947", "Sinais e Sistemas", 4, 60, 5, false, "", "Introdução às Variáveis Complexas|Circuitos Elétricos II|Probabilidade e Estatística"),
        Item("ELE15948", "Projeto Extensionista Integrado I", 2, 60, 5, false, "", "Circuitos Elétricos I"),
        Item("ELE15945", "Laboratório de Eletromagnetismo", 1, 30, 5, false, "", "", "Eletromagnetismo II"),
        Item("ELE15949", "Eletrônica Básica II", 5, 90, 6, false, "", "Eletrônica Básica I"),
        Item("ELE15950", "Máquinas Elétricas", 5, 90, 6, false, "", "Conversão Eletromecânica de Energia"),
        Item("ELE15952", "Princípios de Comunicações", 4, 75, 6, false, "", "Eletromagnetismo II|Sinais e Sistemas|Laboratório de Eletromagnetismo"),
        Item("ELE15951", "Análise e Modelagem de Sistemas Dinâmicos", 4, 60, 6, false, "", "Sinais e Sistemas"),
        Item("EPR15953", "Princípios de Economia", 4, 60, 6, false, "", "Probabilidade e Estatística"),
        Item("ELE15955", "Geração, Transmissão e Distribuição", 4, 60, 7, false, "", "Máquinas Elétricas|Eletromagnetismo II"),
        Item("ELE15956", "Sistemas Realimentados", 4, 60, 7, false, "", "Análise e Modelagem de Sistemas Dinâmicos"),
        Item("ELE15958", "Sistemas e Redes de Comunicação", 4, 60, 7, false, "", "Princípios de Comunicações"),
        Item("ELE15954", "Filtros Analógicos e Digitais", 3, 60, 7, false, "", "Sinais e Sistemas|Eletrônica Básica II"),
        Item("ELE15959", "Projeto Extensionista Integrado II", 2, 60, 7, false, "", "Projeto Extensionista Integrado I"),
        Item("ELE15957", "Laboratório de Controle", 1, 30, 7, false, "", "", "Sistemas Realimentados"),
        Item("ELE15961", "Instalações Elétricas Prediais", 4, 75, 8, false, "", "Geração, Transmissão e Distribuição"),
        Item("ELE15962", "Análise de Sistemas Elétricos de Potência I", 4, 60, 8, false, "", "Geração, Transmissão e Distribuição"),
        Item("EPR12990", "Engenharia Econômica", 4, 60, 8, false, "", "Probabilidade e Estatística"),
        Item("EPR15963", "Gestão Empresarial", 4, 60, 8, false, "", "Princípios de Economia"),
        Item("ELE15960", "Eletrônica de Potência I", 3, 60, 8, false, "", "Eletrônica Básica I|Máquinas Elétricas"),
        Item("HID15964", "Higiene e Segurança do Trabalho", 3, 45, 8, false, "", "", "Gestão Empresarial"),
        Item("ELE16033", "Estágio Supervisionado Obrigatório", 10, 300, 9, false, "", ""),
        Item("ELE15965", "Gestão e Eficiência Energética", 4, 60, 9, false, "", "Instalações Elétricas Prediais"),
        Item("ELE15967", "Instalações Elétricas Industriais", 4, 60, 9, false, "", "Instalações Elétricas Prediais|Análise de Sistemas Elétricos de Potência I"),
        Item("ELE15968", "Projeto Extensionista Integrado III", 2, 60, 9, false, "", "Projeto Extensionista Integrado II"),
        Item("ELE15966", "Trabalho de Conclusão de Curso I", 2, 30, 9, false, "", "Metodologia da Pesquisa Científica|Filtros Analógicos e Digitais|Geração, Transmissão e Distribuição|Sistemas e Redes de Comunicação|Análise e Modelagem de Sistemas Dinâmicos"),
        Item("EPR15969", "Aspectos Legais e Éticos da Engenharia", 4, 60, 10, false, "", "Gestão Empresarial"),
        Item("ELE15970", "Trabalho de Conclusão de Curso II", 2, 60, 10, false, "", "Trabalho de Conclusão de Curso I"),
        Item("ELE15971", "Redes de Computadores e de Automação", 4, 60, null, true, "C,CA,T", "Sistemas e Redes de Comunicação"),
        Item("ELE15972", "Introdução à Fotônica", 4, 60, null, true, "E,T", "Eletromagnetismo II"),
        Item("INF15973", "Lógica para Computação I", 4, 60, null, true, "C", ""),
        Item("INF15974", "Estruturas de Dados", 3, 60, null, true, "C", "Programação Orientada a Objetos"),
        Item("INF15975", "Técnicas de Busca e Ordenação", 3, 60, null, true, "C", "Estruturas de Dados"),
        Item("INF15976", "Programação Web", 3, 60, null, true, "C", "Programação Orientada a Objetos"),
        Item("INF15977", "Programação para Dispositivos Móveis", 3, 60, null, true, "C", "Programação Web"),
        Item("INF15978", "Engenharia de Software I", 4, 60, null, true, "C", "Programação Orientada a Objetos"),
        Item("INF15979", "Banco de Dados I", 4, 60, null, true, "C", "Técnicas de Busca e Ordenação|Engenharia de Software I"),
        Item("INF15980", "Sistemas Operacionais", 3, 60, null, true, "C", "Estruturas de Dados|Sistemas Digitais"),
        Item("INF15981", "Introdução à Ciência de Dados", 4, 60, null, true, "AD", "Programação Orientada a Objetos|Probabilidade e Estatística"),
        Item("ELE15982", "Análise de Dados em Processos Industriais", 4, 60, null, true, "AD,CA", "Sistemas Realimentados"),
        Item("ELE15983", "Visão Computacional", 4, 60, null, true, "AD", "Programação Orientada a Objetos|Álgebra Linear"),
        Item("INF15984", "Programação Linear e Introdução à Otimização", 4, 60, null, true, "AD,CA", "Programação Orientada a Objetos|Álgebra Linear|Cálculo II"),
        Item("ELE15985", "Controle Inteligente", 3, 60, null, true, "AD,CA", "Sistemas Realimentados"),
        Item("ELE15986", "Robótica Móvel", 4, 60, null, true, "C,CA,E", "Filtros Analógicos e Digitais|Sistemas Realimentados"),
        Item("ELE15987", "Introdução a Redes Neurais Profundas", 4, 60, null, true, "AD", "Programação Orientada a Objetos|Sinais e Sistemas"),
        Item("ELE15988", "Mineração de Dados", 4, 60, null, true, "AD", "Programação Orientada a Objetos|Probabilidade e Estatística|Sinais e Sistemas"),
        Item("ELE15989", "Processamento Estatístico de Sinais", 4, 60, null, true, "AD", "Filtros Analógicos e Digitais|Probabilidade e Estatística"),
        Item("ELE15990", "Dinâmica de Máquinas Elétricas", 4, 60, null, true, "SE", "Eletrônica de Potência I"),
        Item("ELE15991", "Transmissão de Energia Elétrica", 4, 60, null, true, "SE", "Análise de Sistemas Elétricos de Potência I"),
        Item("ELE15992", "Distribuição de Energia Elétrica", 3, 45, null, true, "SE", "Geração, Transmissão e Distribuição"),
        Item("ELE15993", "Fontes Renováveis de Energia", 4, 60, null, true, "SE", "Geração, Transmissão e Distribuição"),
        Item("ELE15994", "Subestações", 4, 60, null, true, "SE", "Geração, Transmissão e Distribuição|Instalações Elétricas Industriais"),
        Item("ELE15995", "Laboratório de Sistemas Elétricos de Potência", 1, 30, null, true, "SE", "Análise de Sistemas Elétricos de Potência I"),
        Item("ELE15996", "Proteção de Sistemas Elétricos de Potência", 4, 60, null, true, "SE", "Análise de Sistemas Elétricos de Potência I"),
        Item("ELE15997", "Eletrônica de Potência II", 4, 60, null, true, "E,SE", "Eletrônica de Potência I"),
        Item("ELE15998", "Otimização em Sistemas de Energia Elétrica", 3, 60, null, true, "SE", "Análise de Sistemas Elétricos de Potência I"),
        Item("ELE15999", "Acionamento Elétrico", 3, 45, null, true, "CA,SE", "Dinâmica de Máquinas Elétricas"),
        Item("ELE16000", "Análise de Sistemas Elétricos de Potência II", 4, 60, null, true, "SE", "Análise de Sistemas Elétricos de Potência I"),
        Item("ELE16001", "Geração de Energia Elétrica", 4, 60, null, true, "SE", "Geração, Transmissão e Distribuição"),
        Item("ELE16002", "Regulação e Mercados de Energia Elétrica", 3, 45, null, true, "SE", "Gestão e Eficiência Energética"),
        Item("ELE16003", "Projeto de Sistemas de Automação Industrial", 4, 60, null, true, "CA", "Instrumentação Industrial"),
        Item("ELE16005", "Instrumentação Industrial", 4, 60, null, true, "CA,E", "Eletrônica Básica I"),
        Item("ELE16006", "Controle de Processos Industriais", 3, 60, null, true, "CA", "Sistemas Realimentados"),
        Item("ELE16007", "Controle Preditivo", 3, 60, null, true, "CA", "Sistemas Realimentados"),
        Item("ELE16008", "Otimização de Sistemas", 4, 60, null, true, "AD,CA", "Sinais e Sistemas"),
        Item("ELE16009", "Tópicos de Automação em Ambiente Corporativo", 1, 45, null, true, "CA", "Laboratório de Controle"),
        Item("ELE16010", "Sistemas Embarcados II", 3, 60, null, true, "C,CA,E", "Sistemas Embarcados I"),
        Item("ELE16011", "Sistemas Digitais", 3, 60, null, true, "C,CA,E", "Sistemas Embarcados I"),
        Item("ELE16012", "Microeletrônica", 3, 45, null, true, "E", "Sistemas Embarcados I"),
        Item("ELE16017", "Laboratório de Programação de CLP", 1, 30, null, true, "C,CA", "Laboratório de Controle"),
        Item("ELE16018", "Antenas", 4, 60, null, true, "T", "Princípios de Comunicações"),
        Item("ELE16019", "Comunicação Digital", 4, 60, null, true, "T", "Princípios de Comunicações"),
        Item("ELE16020", "Comunicações Óticas", 4, 60, null, true, "T", "Princípios de Comunicações"),
        Item("ELE16029", "Sensores Ópticos", 2, 45, null, true, "E,T", "Eletromagnetismo II"),
        Item("ELE16030", "Ciência de Redes Aplicada à Engenharia Elétrica", 3, 60, null, true, "AD,T", "Programação Orientada a Objetos"),
        Item("ELE16031", "Redes Elétricas Inteligentes", 3, 60, null, true, "AD,SE,T", "Geração, Transmissão e Distribuição|Princípios de Comunicações"),
        Item("ELE16032", "Tecnologia Assistiva: Estratégias e Práticas na Orientação e Mobilidade", 3, 45, null, true, "C,CA,E", "Sistemas Embarcados I"),
    )

    fun chave(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun semEspaco(s: String) = chave(s).replace(" ", "")

    /** Engenharia Elétrica, Goiabeiras, PPC 2022: vem dentro do app e vale até a pessoa escolher outro curso. */
    val PADRAO = Catalogo(
        id = "engenharia-eletrica-2022", curso = "Engenharia Elétrica", campus = "Goiabeiras (Vitória)", ppc = "2022",
        itens = ITENS_EE, linhas = LINHAS_EE, horasOptativas = 240, horasComplementares = 165, maximoPorEixo = 120,
        complementares = AtividadesComplementares.TIPOS_EE, semestresMin = 10, semestresMax = 15,
        fonte = "https://www.graduacao.ufes.br (PPC de Engenharia Elétrica, 2022)",
    )

    @Volatile var atual: Catalogo = PADRAO

    val LINHAS: Map<String, String> get() = atual.linhas
    val itens: List<Item> get() = atual.itens

    /** Procura pelo código (exato) e depois pelo nome (sem acentos, maiúsculas, pontuação ou espaços: o PDF da UFES quebra palavras). */
    fun buscar(codigo: String?, nome: String?): Item? =
        codigo?.trim()?.uppercase()?.let(atual.porCodigo::get) ?: nome?.let { atual.porNome[semEspaco(it)] }

    enum class Acesso(val rotulo: String) { PODE("Pode fazer"), APOS_SEMESTRE("Pode fazer após este semestre"), TRAVADO("Travado") }

    /**
     * [concluidas] e [cursando]: nomes da matriz. Pré-requisito em curso libera para o próximo semestre.
     * Devolve o acesso e os pré-requisitos que ainda faltam (nem concluídos nem em curso).
     */
    fun acesso(item: Item, concluidas: Set<String>, cursando: Set<String>): Pair<Acesso, List<String>> {
        val faltam = item.preRequisitos.filter { it !in concluidas && it !in cursando }
        val emCurso = item.preRequisitos.any { it !in concluidas && it in cursando }
        return when {
            faltam.isNotEmpty() -> Acesso.TRAVADO
            emCurso -> Acesso.APOS_SEMESTRE
            else -> Acesso.PODE
        } to faltam
    }

    data class Progresso(
        val obrigatoriasFeitas: Int, val obrigatoriasTotal: Int,
        val creditosObrigatoriosFeitos: Int, val creditosObrigatoriosTotal: Int,
        val creditosOptativosFeitos: Int,
        /** Obrigatórias que faltam e não estão sendo cursadas, por período da matriz. */
        val faltando: List<Item>,
        /** Estimativa: períodos da matriz que ainda têm obrigatória pendente (sem contar as que você está cursando). */
        val periodosRestantes: Int,
    )

    fun progresso(concluidas: Set<String>, cursando: Set<String>): Progresso {
        val obrig = itens.filter { !it.optativa }
        val feitas = obrig.filter { it.nome in concluidas }
        val faltando = obrig.filter { it.nome !in concluidas && it.nome !in cursando }.sortedWith(compareBy({ it.periodo ?: 99 }, { it.nome }))
        return Progresso(
            feitas.size, obrig.size, feitas.sumOf { it.creditos }, obrig.sumOf { it.creditos },
            itens.filter { it.optativa && it.nome in concluidas }.sumOf { it.creditos },
            faltando, faltando.mapNotNull { it.periodo }.distinct().size,
        )
    }
}
