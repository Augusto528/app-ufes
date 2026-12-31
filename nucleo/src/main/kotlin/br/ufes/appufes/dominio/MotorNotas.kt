package br.ufes.appufes.dominio

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class TipoAvaliacao(val rotulo: String) {
    PROVA("Prova"),
    TRABALHO("Trabalho"),
    LISTA("Lista de exercícios"),
    SEMINARIO("Seminário"),
    PRATICA("Atividade prática"),
    SUBSTITUTIVA("Substitutiva"),
    PROVA_FINAL("Prova final"),
    OUTRA("Outra"),
}

enum class StatusAvaliacao(val rotulo: String) { PENDENTE("Pendente"), REALIZADA("Realizada, sem nota"), CORRIGIDA("Corrigida") }

enum class MetodoMedia(val rotulo: String) {
    PONDERADA("Média ponderada pelos pesos"),
    SOMA_PONTOS("Soma de pontos (nota máxima de cada uma)"),
}

data class ItemAvaliacao(
    val id: Long,
    val tipo: TipoAvaliacao,
    /** Peso relativo (ex.: 0,3 ou 30). Se todos forem zero, as avaliações valem igual. */
    val peso: BigDecimal,
    val notaMaxima: BigDecimal = BigDecimal.TEN,
    val nota: BigDecimal?,
    val status: StatusAvaliacao,
    /** Categoria da matéria; nula = a avaliação entra sozinha, com o próprio peso. */
    val categoriaId: Long? = null,
) {
    val corrigida: Boolean get() = status == StatusAvaliacao.CORRIGIDA && nota != null
}

/** Como uma categoria transforma as notas das suas avaliações numa nota de 0 a 10. */
enum class CalculoCategoria(val rotulo: String) {
    SOMA("Soma dos pontos"), MEDIA("Média das notas"), PONDERADA("Média ponderada"),
}

data class CategoriaNotas(val id: Long, val peso: BigDecimal, val calculo: CalculoCategoria, val descartarMenor: Boolean)

enum class DestinoExtra(val rotulo: String) { MEDIA("Média final"), CATEGORIA("Categoria"), AVALIACAO("Avaliação") }

/** [alvoId]: id da categoria ou da avaliação; nulo para a média final. Pontos na escala do destino. */
data class PontoExtra(val pontos: BigDecimal, val destino: DestinoExtra, val alvoId: Long?)

data class ConfigNotas(
    val categorias: List<CategoriaNotas> = emptyList(),
    val extras: List<PontoExtra> = emptyList(),
    val limitarAvaliacao: Boolean = false,
    val limitarCategoria: Boolean = true,
    val limitarMedia: Boolean = true,
)

/** Padrões do Regimento Geral da UFES: média 7 dispensa a final; nota final = (média + prova final) / 2, aprovado com 5. */
data class RegraAprovacao(
    val metodo: MetodoMedia = MetodoMedia.PONDERADA,
    val mediaAprovacao: BigDecimal = BigDecimal("7"),
    val temProvaFinal: Boolean = true,
    val mediaMinimaFinal: BigDecimal = BigDecimal("5"),
)

enum class Situacao(val rotulo: String) {
    SEM_NOTAS("Aguardando notas"),
    EM_ANDAMENTO("Em andamento"),
    APROVADO("Aprovado"),
    EM_PROVA_FINAL("Prova final"),
    APROVADO_NA_FINAL("Aprovado na final"),
    REPROVADO("Reprovado"),
}

/** Todos os valores em escala 0 a 10. Campos "real" usam só notas corrigidas; "projetada" usa as simulações. */
data class ResultadoNotas(
    /** Média só das avaliações corrigidas (pendentes não contam como zero). */
    val mediaParcial: BigDecimal?,
    /** Pontos já garantidos na média da disciplina (pendentes contam zero). */
    val pontuacaoAcumulada: BigDecimal,
    /** Média se tirar nota máxima em tudo que falta. */
    val maximoPossivel: BigDecimal,
    val pendentes: Int,
    /** Média necessária nas avaliações restantes para atingir a média de aprovação; nulo se não há pendentes. */
    val necessariaNasRestantes: BigDecimal?,
    /** Média final com as notas simuladas; nulo se alguma pendente não foi simulada. */
    val mediaProjetada: BigDecimal?,
    val situacao: Situacao,
    /** Média da disciplina antes da prova final, quando todas as avaliações estão corrigidas. */
    val mediaSemestre: BigDecimal?,
    val notaNecessariaNaFinal: BigDecimal?,
    /** Nota que vai para o histórico/CR, quando já definida. */
    val notaFinal: BigDecimal?,
)

object MotorNotas {
    /** Matéria já encerrada que veio do histórico (nota final sem avaliações): a nota oficial vira a média e a nota final. */
    fun doHistorico(nota: BigDecimal, aprovada: Boolean) = ResultadoNotas(
        nota, nota, nota, 0, null, null, if (aprovada) Situacao.APROVADO else Situacao.REPROVADO, nota, null, nota,
    )

    private val MC = MathContext(34)
    private val DEZ = BigDecimal.TEN
    private val DOIS = BigDecimal("2")

    /** [simulacoes]: id da avaliação -> nota hipotética, na escala da própria avaliação. */
    fun calcular(
        avaliacoes: List<ItemAvaliacao>,
        regra: RegraAprovacao = RegraAprovacao(),
        simulacoes: Map<Long, BigDecimal> = emptyMap(),
        config: ConfigNotas = ConfigNotas(),
    ): ResultadoNotas {
        val final = avaliacoes.firstOrNull { it.tipo == TipoAvaliacao.PROVA_FINAL }
        val base = avaliacoes.filter { it.tipo != TipoAvaliacao.PROVA_FINAL && it.tipo != TipoAvaliacao.SUBSTITUTIVA }
        if (base.isEmpty()) return ResultadoNotas(null, BigDecimal.ZERO, DEZ, 0, null, null, Situacao.SEM_NOTAS, null, null, null)

        fun corrigida(a: ItemAvaliacao) = a.takeIf(ItemAvaliacao::corrigida)?.nota
        // Pendentes valendo x (0 a 10) na escala de cada uma: x = 0 é o garantido, x = 10 é o máximo.
        fun comPendentes(x: BigDecimal) = media(avaliacoes, regra, config) { a -> corrigida(a) ?: x.multiply(a.notaMaxima, MC).divide(DEZ, MC) }!!

        val pendentes = base.count { corrigida(it) == null }
        val parcial = media(avaliacoes, regra, config, soComNota = true, nota = ::corrigida)
        val acumulada = comPendentes(BigDecimal.ZERO)
        val maximo = comPendentes(DEZ)
        val necessaria = if (pendentes == 0) null else necessaria(regra.mediaAprovacao, acumulada, maximo, ::comPendentes)
        val projetada = if (base.any { corrigida(it) == null && it.id !in simulacoes }) null else
            media(avaliacoes, regra, config) { simulacoes[it.id] ?: corrigida(it) }

        if (pendentes > 0) {
            val sit = if (parcial == null) Situacao.SEM_NOTAS else Situacao.EM_ANDAMENTO
            return ResultadoNotas(parcial, acumulada, maximo, pendentes, necessaria, projetada, sit, null, null, null)
        }
        val media = acumulada
        val (sit, precisaFinal, notaFinal) = when {
            media >= regra.mediaAprovacao -> Triple(Situacao.APROVADO, null, media)
            !regra.temProvaFinal -> Triple(Situacao.REPROVADO, null, media)
            final != null && final.corrigida -> {
                val nf = (media + normalizada(final.nota!!, final.notaMaxima)).divide(DOIS, MC)
                Triple(if (nf >= regra.mediaMinimaFinal) Situacao.APROVADO_NA_FINAL else Situacao.REPROVADO, null, nf)
            }
            else -> Triple(Situacao.EM_PROVA_FINAL, (regra.mediaMinimaFinal.multiply(DOIS) - media).max(BigDecimal.ZERO), null)
        }
        return ResultadoNotas(parcial, acumulada, maximo, 0, null, projetada, sit, media, precisaFinal, notaFinal)
    }

    /**
     * Nota de 0 a 10 de uma categoria, só com o que já tem nota (nulo se nada tem): a mesma que entra na média, com pontos
     * extras, descarte e substitutiva. As outras avaliações continuam na conta com peso zero, porque a substitutiva olha para todas as provas.
     */
    fun notaDaCategoria(avaliacoes: List<ItemAvaliacao>, regra: RegraAprovacao, config: ConfigNotas, categoriaId: Long): BigDecimal? {
        val alvo = config.categorias.firstOrNull { it.id == categoriaId } ?: return null
        val resto = CategoriaNotas(Long.MIN_VALUE, BigDecimal.ZERO, CalculoCategoria.SOMA, descartarMenor = false)
        return media(
            avaliacoes.map { if (it.categoriaId == categoriaId) it else it.copy(categoriaId = resto.id) }, regra,
            config.copy(categorias = listOf(alvo.copy(peso = BigDecimal.ONE), resto), extras = config.extras.filter { it.destino != DestinoExtra.MEDIA }, limitarMedia = false),
            soComNota = true,
        ) { a -> a.takeIf(ItemAvaliacao::corrigida)?.nota }
    }

    /**
     * [necessaria] (0 a 10, fração do valor de cada pendente) na escala de cada pendente: uma entrada por nota máxima
     * diferente, como (nota, máximo). Arredonda para cima, para nunca prometer menos do que precisa.
     */
    fun naEscala(necessaria: BigDecimal, pendentes: List<ItemAvaliacao>): List<Pair<BigDecimal, BigDecimal>> =
        pendentes.filter { it.tipo != TipoAvaliacao.PROVA_FINAL && it.tipo != TipoAvaliacao.SUBSTITUTIVA && !it.corrigida }
            .map { it.notaMaxima.stripTrailingZeros().let { m -> if (m.scale() < 0) m.setScale(0) else m } }.distinct().sorted()
            .map { max -> necessaria.multiply(max, MC).divide(DEZ, MC).setScale(2, RoundingMode.UP) to max }

    /**
     * Menor x (0 a 10, igual em todas as pendentes) que leva à [meta]. Se a média cresce em linha reta com x, a conta é exata;
     * com descarte, pontos extras ou limites, busca o valor e arredonda para cima (2 casas), para nunca prometer menos do que precisa.
     * Mais que 10 = não dá para passar direto.
     */
    private fun necessaria(meta: BigDecimal, acumulada: BigDecimal, maximo: BigDecimal, f: (BigDecimal) -> BigDecimal): BigDecimal? {
        if (acumulada >= meta) return BigDecimal.ZERO
        val alcance = maximo - acumulada
        if (alcance.signum() == 0) return null
        val linear = (meta - acumulada).multiply(DEZ, MC).divide(alcance, MC)
        val meio = f(BigDecimal("5"))
        if ((meio - acumulada.add(maximo).divide(DOIS, MC)).abs() < BigDecimal("1E-20") || maximo < meta) return linear
        var lo = BigDecimal.ZERO
        var hi = DEZ
        repeat(40) {
            val m = lo.add(hi).divide(DOIS, MC)
            if (f(m) >= meta) hi = m else lo = m
        }
        return hi.setScale(2, RoundingMode.UP)
    }

    /**
     * Alerta "pedindo atenção", só com o que já foi aplicado e corrigido: média das avaliações com nota abaixo da média
     * de aprovação, na final, reprovado, ou já sem como passar direto. Avaliação futura nunca conta como zero.
     */
    fun precisaAtencao(r: ResultadoNotas, mediaAprovacao: BigDecimal): Boolean =
        r.situacao == Situacao.EM_PROVA_FINAL || r.situacao == Situacao.REPROVADO ||
            (r.mediaParcial != null && r.mediaParcial < mediaAprovacao) ||
            (r.necessariaNasRestantes != null && r.necessariaNasRestantes > DEZ)

    private class Grupo(val peso: BigDecimal, val membros: List<ItemAvaliacao>, val categoria: CategoriaNotas?)

    /**
     * Média de 0 a 10. Cada categoria vira uma nota de 0 a 10 com o seu peso; avaliação sem categoria entra sozinha com o
     * próprio peso (sem categorias, é a média ponderada de sempre). [soComNota]: ignora avaliações sem nota (média parcial);
     * nulo se nenhuma tem nota.
     */
    private fun media(
        avaliacoes: List<ItemAvaliacao>, regra: RegraAprovacao, config: ConfigNotas, soComNota: Boolean = false,
        nota: (ItemAvaliacao) -> BigDecimal?,
    ): BigDecimal? {
        val base = avaliacoes.filter { it.tipo != TipoAvaliacao.PROVA_FINAL && it.tipo != TipoAvaliacao.SUBSTITUTIVA }
        val extrasAv = config.extras.filter { it.destino == DestinoExtra.AVALIACAO }.groupBy { it.alvoId }
        val notas = HashMap<Long, BigDecimal>()
        for (a in base) {
            val n = nota(a) ?: continue
            notas[a.id] = n + (extrasAv[a.id]?.sumOf { it.pontos } ?: BigDecimal.ZERO)
        }
        // Substitutiva: troca a menor nota de prova (em %), se for maior que ela.
        avaliacoes.filter { it.tipo == TipoAvaliacao.SUBSTITUTIVA }.forEach { sub ->
            val notaSub = nota(sub)?.let { normalizada(it, sub.notaMaxima) } ?: return@forEach
            val menor = base.filter { it.tipo == TipoAvaliacao.PROVA && it.id in notas }
                .minByOrNull { normalizada(notas.getValue(it.id), it.notaMaxima) } ?: return@forEach
            if (notaSub > normalizada(notas.getValue(menor.id), menor.notaMaxima)) notas[menor.id] = notaSub.multiply(menor.notaMaxima, MC).divide(DEZ, MC)
        }
        if (config.limitarAvaliacao) base.forEach { a -> notas[a.id]?.let { notas[a.id] = it.min(a.notaMaxima) } }
        fun pct(a: ItemAvaliacao) = normalizada(notas.getValue(a.id), a.notaMaxima)

        val categorias = config.categorias.associateBy { it.id }
        val todosPesosZero = base.all { it.peso.signum() == 0 }
        val grupos = base.filter { it.categoriaId == null || it.categoriaId !in categorias }.map { a ->
            Grupo(when { regra.metodo == MetodoMedia.SOMA_PONTOS -> a.notaMaxima; todosPesosZero -> BigDecimal.ONE; else -> a.peso }, listOf(a), null)
        } + config.categorias.mapNotNull { c -> base.filter { it.categoriaId == c.id }.ifEmpty { null }?.let { Grupo(c.peso, it, c) } }

        val extrasCat = config.extras.filter { it.destino == DestinoExtra.CATEGORIA }.groupBy { it.alvoId }
        var somaPesos = BigDecimal.ZERO
        var pontos = BigDecimal.ZERO
        for (g in grupos) {
            var membros = g.membros.filter { it.id in notas }
            if (membros.isEmpty()) continue
            val c = g.categoria
            val valorGrupo = if (c == null) pct(membros[0]) else {
                // Só descarta quando todas já têm nota: antes disso não dá para saber qual é a menor.
                if (c.descartarMenor && membros.size == g.membros.size && membros.size >= 2) membros = membros - membros.minBy(::pct)
                val n = when (c.calculo) {
                    CalculoCategoria.SOMA -> membros.sumOf { notas.getValue(it.id) }.multiply(DEZ, MC).divide(membros.sumOf { it.notaMaxima }, MC)
                    CalculoCategoria.MEDIA -> membros.sumOf(::pct).divide(BigDecimal(membros.size), MC)
                    CalculoCategoria.PONDERADA -> membros.sumOf { it.peso }.let { sp ->
                        if (sp.signum() == 0) membros.sumOf(::pct).divide(BigDecimal(membros.size), MC)
                        else membros.sumOf { pct(it).multiply(it.peso, MC) }.divide(sp, MC)
                    }
                } + (extrasCat[c.id]?.sumOf { it.pontos } ?: BigDecimal.ZERO)
                if (config.limitarCategoria) n.min(DEZ) else n
            }
            somaPesos += g.peso
            pontos += valorGrupo.multiply(g.peso, MC)
        }
        if (somaPesos.signum() == 0) return if (soComNota) null else BigDecimal.ZERO
        val m = pontos.divide(somaPesos, MC) + config.extras.filter { it.destino == DestinoExtra.MEDIA }.sumOf { it.pontos }
        return if (config.limitarMedia) m.min(DEZ) else m
    }

    private fun normalizada(nota: BigDecimal, maxima: BigDecimal): BigDecimal =
        if (maxima.compareTo(DEZ) == 0) nota else nota.multiply(DEZ, MC).divide(maxima, MC)
}
