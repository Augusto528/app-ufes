package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.dominio.SituacaoFrequencia
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Collator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.flowOf

// Tela inicial compartilhada entre o celular e o PC: números do semestre, cards das matérias e o painel do sininho.

/** Cor de cada matéria do semestre: a mesma na grade, nas faltas e nos cards. */
fun coresDasMaterias(ids: Collection<Long>): Map<Long, Color> =
    ids.sorted().withIndex().associate { (i, id) -> id to Etiquetas.materias[i % Etiquetas.materias.size] }

/** A cor de uma matéria quando só ela está aberta: consulta as outras do semestre para bater com a grade. */
@Composable
fun corDaMateria(d: Disciplina?, dao: DisciplinaDao): Color {
    val irmas by remember(d?.semestreId) { d?.let { dao.doSemestre(it.semestreId, false) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    return coresDasMaterias(irmas.map { it.id })[d?.id] ?: MaterialTheme.colorScheme.primary
}

/** Cor do "Precisa de X": fácil (até 5), médio (até 7), difícil (até 8,5), muito difícil (acima). */
fun corDificuldade(n: BigDecimal): Color = when {
    n <= BigDecimal(5) -> Etiquetas.verde
    n <= BigDecimal(7) -> Etiquetas.azul
    n <= BigDecimal("8.5") -> Etiquetas.amarelo
    else -> Etiquetas.laranja
}

fun saudacao(hora: Int) = when (hora) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }

/** Dias diferentes em que há falta marcada. */
fun diasComFalta(aulas: List<Aula>): Set<LocalDate> = aulas.filter { it.estado != EstadoAula.CANCELADA && MotorFrequencia.faltaRegistrada(it.info()) }.map { it.data }.toSet()

/** Aulas de hoje que ainda podem receber falta (para o "Faltei hoje"). */
fun aulasDeHojeSemFalta(aulas: List<Aula>, ids: Set<Long>, hoje: LocalDate): List<Aula> = aulas.filter {
    it.data == hoje && it.disciplinaId in ids && it.estado != EstadoAula.CANCELADA && it.estado != EstadoAula.NAO_ACONTECEU && !MotorFrequencia.faltaRegistrada(it.info())
}

/** Números do topo, com as mesmas contas de sempre: CR truncado, média pesada por crédito e atenção por nota ou falta. */
class NumerosSemestre(
    val cr: BigDecimal?, val projecao: BigDecimal?, val media: BigDecimal?, val diasFalta: Int, val horasFalta: Int,
    val proxima: Avaliacao?, val nomeProxima: String, val atencao: Int,
) {
    companion object {
        fun de(
            ativas: List<Disciplina>, resultados: Map<Long, ResultadoNotas>, frequencias: Map<Long, ResultadoFrequencia?>,
            avaliacoes: List<Avaliacao>, aulas: List<Aula>, tentativas: List<MotorCR.Tentativa>, hoje: LocalDate,
        ): NumerosSemestre {
            val comMedia = ativas.mapNotNull { d -> resultados[d.id]?.mediaParcial?.let { d to it } }
            val peso = comMedia.sumOf { (d, _) -> d.creditos.coerceAtLeast(1) }
            // PROJEÇÃO: CR oficial + matérias em curso com a média do que já foi corrigido (pendente não conta como zero).
            val emCurso = ativas.filter { it.situacao == SituacaoDisciplina.CURSANDO && it.creditos > 0 }
                .mapNotNull { d -> resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial }?.let { MotorCR.Tentativa(it, d.creditos) } }
            val nomes = ativas.associate { it.id to it.nome }
            val proxima = avaliacoes.filter { it.nota == null && it.disciplinaId in nomes && it.data != null && it.data >= hoje }.minByOrNull { it.data!! }
            return NumerosSemestre(
                cr = MotorCR.calcular(tentativas),
                projecao = if (emCurso.isEmpty()) null else MotorCR.calcular(tentativas + emCurso),
                media = if (comMedia.isEmpty()) null else comMedia.sumOf { (d, m) -> m * BigDecimal(d.creditos.coerceAtLeast(1)) }.divide(BigDecimal(peso), 10, RoundingMode.HALF_UP),
                diasFalta = diasComFalta(aulas.filter { it.disciplinaId in nomes }).size,
                horasFalta = ativas.sumOf { frequencias[it.id]?.faltasRegistradas ?: 0 },
                proxima = proxima, nomeProxima = proxima?.let { nomes[it.disciplinaId] }.orEmpty(),
                atencao = ativas.count { d ->
                    resultados[d.id]?.let { MotorNotas.precisaAtencao(it, d.mediaAprovacao) } == true || (frequencias[d.id]?.situacao ?: SituacaoFrequencia.OK) != SituacaoFrequencia.OK
                },
            )
        }
    }
}

/** Grade dos números: três por linha em quadradinhos (celular) ou duas por linha num bloco só (lateral do PC). */
@Composable
fun GradeNumeros(
    n: NumerosSemestre, bloco: Boolean, simular: () -> Unit, abrirMateria: (Long) -> Unit,
    mostrarCr: Boolean = true, mostrarNumeros: Boolean = true, mostrarProva: Boolean = true,
) {
    class Num(val valor: String, val rotulo: String, val cor: Color? = null, val extra: Pair<String, Color>? = null, val clique: (() -> Unit)? = null)
    val dif = if (n.cr != null && n.projecao != null) n.projecao.setScale(2, RoundingMode.DOWN) - n.cr.setScale(2, RoundingMode.DOWN) else null
    val itens = buildList {
        if (mostrarCr) {
            add(Num(crTexto(n.cr), "CR acumulado", MaterialTheme.colorScheme.primary, clique = simular))
            add(Num(crTexto(n.projecao), "projeção · E se…", clique = simular,
                extra = dif?.takeIf { it.signum() != 0 }?.let { (if (it.signum() > 0) "+" else "") + it.toPlainString().replace('.', ',') to if (it.signum() > 0) Etiquetas.verde else Etiquetas.vermelho }))
        }
        if (mostrarNumeros) {
            add(Num(n.media?.let(::formatarNota) ?: "—", "média parcial"))
            add(Num("${n.diasFalta}", (if (n.diasFalta == 1) "dia" else "dias") + " de falta (${n.horasFalta} h)"))
        }
        if (mostrarProva) n.proxima?.let { p -> add(Num("%02d/%02d".format(p.data!!.dayOfMonth, p.data!!.monthValue), "próxima: ${p.nome} · ${n.nomeProxima.let { if (it.length > 20) abreviarNome(it) else it }}") { abrirMateria(p.disciplinaId) }) }
        if (mostrarNumeros) add(Num("${n.atencao}", if (n.atencao == 1) "matéria em atenção" else "matérias em atenção"))
    }
    if (itens.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val colunas = if (bloco) 2 else 3
    Column(
        if (bloco) Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(c.surfaceContainer).padding(14.dp) else Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (bloco) 12.dp else 6.dp),
    ) {
        itens.chunked(colunas).forEach { linha ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(if (bloco) 14.dp else 6.dp)) {
                linha.forEach { i ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .let { m -> if (bloco) m else m.clip(MaterialTheme.shapes.small).background(c.surfaceContainer) }
                            .let { m -> i.clique?.let { m.clickable(onClick = it) } ?: m }
                            .let { m -> if (bloco) m else m.padding(horizontal = 10.dp, vertical = 8.dp) },
                    ) {
                        Text(buildAnnotatedString {
                            append(i.valor)
                            i.extra?.let { (t, cor) -> withStyle(SpanStyle(color = cor, fontSize = 11.5.sp)) { append(" $t") } }
                        }, style = MaterialTheme.typography.titleLarge, color = i.cor ?: c.onSurface, maxLines = 1)
                        Text(i.rotulo, fontSize = 11.sp, lineHeight = 14.5.sp, color = c.onSurfaceVariant)
                    }
                }
                repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Botão do topo da tela inicial. O principal é verde, com cantos mais quadrados. */
@Composable
fun BotaoTopo(texto: String, modifier: Modifier = Modifier, principal: Boolean = false, icone: ImageVector? = null, clique: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Button(
        clique, modifier.defaultMinSize(minHeight = 42.dp), shape = if (principal) RoundedCornerShape(16.dp) else CircleShape, contentPadding = PaddingValues(horizontal = 12.dp),
        colors = if (principal) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(containerColor = c.surfaceContainer, contentColor = c.onSurface),
    ) {
        icone?.let { Icon(it, null, Modifier.padding(end = 6.dp).size(19.dp)) }
        Text(texto, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, softWrap = false)
    }
}

/** Ordem dos cards da tela inicial. O nome de cada opção fica salvo nas preferências. */
enum class OrdemMaterias(val rotulo: String) {
    PADRAO("Padrão"), URGENTE("Mais urgente"), NOTA("Nota"), ALFABETICA("A–Z");

    companion object { fun de(nome: String?) = entries.firstOrNull { it.name == nome } ?: PADRAO }
}

/**
 * Padrão: obrigatórias antes das optativas. Mais urgente: a próxima avaliação sem nota mais perto primeiro.
 * Nota: a do anel, da maior para a menor (ou o contrário, com [crescente]). Quem não tem data ou nota vai para o fim.
 */
fun ordenarMaterias(
    materias: List<Disciplina>, ordem: OrdemMaterias, crescente: Boolean, resultados: Map<Long, ResultadoNotas>, avaliacoes: List<Avaliacao>, hoje: LocalDate,
): List<Disciplina> {
    val porNome = compareBy<Disciplina, String>(Collator.getInstance(Locale.forLanguageTag("pt-BR"))) { it.nome }
    return when (ordem) {
        OrdemMaterias.PADRAO -> materias.sortedBy { it.optativa }
        OrdemMaterias.ALFABETICA -> materias.sortedWith(porNome)
        OrdemMaterias.NOTA -> {
            val notas = materias.associate { d -> d.id to (resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial } ?: d.notaFinal) }
            val valor: Comparator<BigDecimal> = if (crescente) naturalOrder() else reverseOrder()
            materias.sortedWith(compareBy<Disciplina, BigDecimal?>(nullsLast(valor)) { notas[it.id] }.then(porNome))
        }
        OrdemMaterias.URGENTE -> {
            val proximas = avaliacoes.filter { it.nota == null && it.data != null && it.data >= hoje }.groupBy { it.disciplinaId }.mapValues { (_, l) -> l.minOf { it.data!! } }
            materias.sortedWith(compareBy<Disciplina, LocalDate?>(nullsLast()) { d -> proximas[d.id].takeIf { d.situacao == SituacaoDisciplina.CURSANDO } }.then(porNome))
        }
    }
}

/** "Ordenar:" e as opções numa pílula. Tocar de novo em "Nota" inverte a direção. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeletorOrdem(ordem: OrdemMaterias, crescente: Boolean, margem: Dp = 18.dp, mudar: (OrdemMaterias, crescente: Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text("Ordenar:", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(Modifier.clip(CircleShape).background(c.surfaceContainer).horizontalScroll(rememberScrollState()).padding(4.dp)) {
            OrdemMaterias.entries.forEach { o ->
                val escolhida = o == ordem
                Box(
                    Modifier.clip(CircleShape).background(if (escolhida) c.surfaceContainerHighest else Color.Transparent)
                        .selectable(escolhida, role = Role.Tab) { mudar(o, o == OrdemMaterias.NOTA && escolhida && !crescente) }
                        .defaultMinSize(minHeight = 38.dp).padding(horizontal = margem),
                    contentAlignment = Alignment.Center,
                ) {
                    val seta = if (o == OrdemMaterias.NOTA && escolhida) (if (crescente) " ↑" else " ↓") else ""
                    Text(o.rotulo + seta, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = c.onSurface, maxLines = 1, softWrap = false,
                        modifier = if (seta.isEmpty()) Modifier else Modifier.semantics { contentDescription = if (crescente) "Nota, da menor para a maior" else "Nota, da maior para a menor" })
                }
            }
        }
    }
}

/** Card da matéria: anel da média, situação, dados, próxima avaliação e faltas. Com [esticar], a altura vem de fora e as faltas ficam no pé. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardMateria(d: Disciplina, cor: Color, r: ResultadoNotas?, f: ResultadoFrequencia?, avaliacoes: List<Avaliacao>, aulas: List<Aula>, hoje: LocalDate, esticar: Boolean = false, abrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(c.surfaceContainer)
            // Brilho leve da cor da matéria no canto.
            .drawBehind {
                val centro = Offset(size.width - 20.dp.toPx(), 20.dp.toPx())
                val raio = 130.dp.toPx()
                drawCircle(Brush.radialGradient(0f to cor.copy(alpha = 0.17f), 0.45f to cor.copy(alpha = 0.12f), 1f to Color.Transparent, center = centro, radius = raio), raio, centro)
            }
            .clickable(onClick = abrir).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AnelMedia(r?.mediaParcial, d.mediaAprovacao)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(d.nome, style = MaterialTheme.typography.titleLarge, fontSize = 17.sp, maxLines = 3)
                val (texto, corTexto) = situacaoDaMateria(d, r, avaliacoes)
                Etiqueta(texto, corTexto)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Etiqueta(if (d.optativa) "Optativa" else "Obrigatória", if (d.optativa) Etiquetas.roxo else Etiquetas.verde)
            Text("${plural(d.creditos, "crédito")} · ${d.cargaHoraria} h", Modifier.background(c.surfaceContainerHighest, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (d.optativa) CatalogoCurso.buscar(d.codigo, d.nome)?.siglasLinhas.orEmpty().forEach { Etiqueta(CatalogoCurso.LINHAS[it] ?: it, corDaLinha(it)) }
            if (d.codigo.isNotBlank()) Text(d.codigo, Modifier.padding(horizontal = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        if (r != null) Text(
            when {
                r.notaFinal != null -> "Nota final ${formatarNota(r.notaFinal!!)}"
                r.pendentes == 0 && r.mediaParcial == null -> "Nenhuma avaliação cadastrada"
                else -> listOf(if (r.mediaParcial == null) "Nenhuma nota lançada ainda" else "Média parcial", plural(r.pendentes, "pendente"), "máx. possível ${formatarNota(r.maximoPossivel)}").joinToString(" · ")
            },
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
        )
        avaliacoes.filter { it.nota == null && it.data != null && it.data >= hoje }.minByOrNull { it.data!! }?.let { p ->
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(c.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icones.Calendarios, null, Modifier.size(16.dp), tint = cor)
                Text(buildAnnotatedString {
                    append("Próxima: "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.nome) }
                    append(" ${emDias(p.data!!, hoje)}" + if (p.data!! > hoje.plusDays(1)) " (${p.data!!.format(DATA_CURTA)})" else "")
                }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (f != null) Box(if (esticar) Modifier.weight(1f) else Modifier, contentAlignment = Alignment.BottomStart) { FaltasDaMateria(f, cor, diasComFalta(aulas).size) }
    }
}

private fun situacaoDaMateria(d: Disciplina, r: ResultadoNotas?, avaliacoes: List<Avaliacao>): Pair<String, Color> = when {
    d.arquivada -> "Arquivada" to Etiquetas.azul
    d.situacao != SituacaoDisciplina.CURSANDO -> d.situacao.rotulo to (if (d.situacao == SituacaoDisciplina.APROVADO) Etiquetas.verde else Etiquetas.vermelho)
    r == null || r.mediaParcial == null -> "Sem notas" to Etiquetas.azul
    r.notaNecessariaNaFinal != null -> "Precisa de ${formatarNota(r.notaNecessariaNaFinal!!)} na final" to Etiquetas.vermelho
    r.necessariaNasRestantes != null ->
        if (r.necessariaNasRestantes!! > BigDecimal.TEN) "Não passa direto" to Etiquetas.vermelho
        else "Precisa de ${textoNecessaria(r.necessariaNasRestantes!!, avaliacoes.map { it.item() })}" to corDificuldade(r.necessariaNasRestantes!!)
    else -> r.situacao.rotulo to Etiquetas.verde
}

private fun emDias(data: LocalDate, hoje: LocalDate) = when (val n = ChronoUnit.DAYS.between(hoje, data)) { 0L -> "hoje"; 1L -> "amanhã"; else -> "em $n dias" }

/** Quanto ainda pode faltar, em dias de aula (e horas), com a cor da situação. */
fun textoPodeFaltar(f: ResultadoFrequencia): Pair<String, Color> = when {
    f.situacao == SituacaoFrequencia.REPROVADO -> "passou do limite de faltas" to Etiquetas.vermelho
    f.podeFaltarEncontros > 0 -> "pode faltar mais ${plural(f.podeFaltarEncontros, "dia")} (${f.faltasRestantes} h)" to if (f.situacao == SituacaoFrequencia.OK) Etiquetas.verde else Etiquetas.amarelo
    f.situacao == SituacaoFrequencia.CRITICO -> "não pode faltar mais (${f.faltasRestantes.coerceAtLeast(0)} h)" to Etiquetas.vermelho
    // Sem aulas pela frente: só diz quanto sobrou.
    else -> "dentro do limite (sobram ${f.faltasRestantes} h)" to if (f.situacao == SituacaoFrequencia.OK) Etiquetas.verde else Etiquetas.amarelo
}

/** Barra do limite na cor da matéria; só o texto do "pode faltar" muda de verde para amarelo e vermelho. */
@Composable
fun FaltasDaMateria(f: ResultadoFrequencia, cor: Color, dias: Int, titulo: @Composable () -> Unit = {
    Text("Faltas", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
}) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val (texto, corTexto) = textoPodeFaltar(f)
        PontasDaLinha(titulo) { Text(texto, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = corTexto) }
        BarraProgresso(if (f.limite == 0) 0f else (f.faltasRegistradas + f.faltasIncertas).toFloat() / f.limite, cor)
        Text(textoFaltas(f, dias), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "2 dias de falta (4 h) · presença 88,9%", com o limite no meio quando pedido. */
fun textoFaltas(f: ResultadoFrequencia, dias: Int, limite: Int? = null): String {
    val dadas = f.horasPresente + f.faltasRegistradas
    return listOfNotNull(
        if (dias == 0) "nenhuma falta" else "${plural(dias, "dia")} de falta (${f.faltasRegistradas} h)",
        if (f.faltasIncertas > 0) "${f.faltasIncertas} h incertas" else null,
        limite?.let { "limite $it h" },
        if (dadas > 0) "presença " + BigDecimal(f.horasPresente * 100).divide(BigDecimal(dadas), 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',') + "%" else null,
    ).joinToString(" · ")
}

/** Um texto em cada ponta; se os dois não couberem na linha, o segundo desce inteiro, alinhado à direita. */
@Composable
private fun PontasDaLinha(esquerda: @Composable () -> Unit, direita: @Composable () -> Unit) {
    Layout({ Box { esquerda() }; Box { direita() } }, Modifier.fillMaxWidth()) { itens, limites ->
        val solto = limites.copy(minWidth = 0, minHeight = 0)
        val (a, b) = itens.map { it.measure(solto) }
        val juntos = a.width + 10.dp.roundToPx() + b.width <= limites.maxWidth
        val altura = if (juntos) maxOf(a.height, b.height) else a.height + 2.dp.roundToPx() + b.height
        layout(limites.maxWidth, altura) {
            a.placeRelative(0, if (juntos) (altura - a.height) / 2 else 0)
            b.placeRelative(limites.maxWidth - b.width, if (juntos) (altura - b.height) / 2 else altura - b.height)
        }
    }
}

/** Um aviso do sininho; [quando] pode ter duas linhas curtas. */
class Aviso(val quando: String, val titulo: String, val texto: String, val abrir: () -> Unit)

/** Avisos de hoje: próxima aula, próxima avaliação, estudo do dia e avaliações passadas sem nota. */
fun avisosDeHoje(
    disciplinas: List<Disciplina>, aulas: List<Aula>, avaliacoes: List<Avaliacao>, estudo: List<Pair<String, Int>>, agora: LocalDateTime,
    abrirMateria: (Long) -> Unit, abrir: (String) -> Unit,
): List<Aviso> = buildList {
    val hoje = agora.toLocalDate()
    val nomes = disciplinas.filter { !it.arquivada }.associate { it.id to it.nome }
    fun dia(d: LocalDate) = when (d) { hoje -> "hoje"; hoje.plusDays(1) -> "amanhã"; hoje.minusDays(1) -> "ontem"; else -> "%02d/%02d".format(d.dayOfMonth, d.monthValue) }
    aulas.filter { it.estado == EstadoAula.PREVISTA && it.disciplinaId in nomes && LocalDateTime.of(it.data, it.fim) > agora }
        .minWithOrNull(compareBy({ it.data }, { it.inicio }))?.let { a ->
            val agoraMesmo = LocalDateTime.of(a.data, a.inicio) <= agora
            add(Aviso(if (agoraMesmo) "agora\naté ${hora(a.fim)}" else "${dia(a.data)}\n${hora(a.inicio)}", "Próxima aula", nomes.getValue(a.disciplinaId)) { abrirMateria(a.disciplinaId) })
        }
    val pendentes = avaliacoes.filter { it.nota == null && it.disciplinaId in nomes && it.data != null }
    pendentes.filter { it.data!! >= hoje }.minByOrNull { it.data!! }?.let { p ->
        val quando = if (p.data!! <= hoje.plusDays(1)) dia(p.data!!) else p.data!!.format(DATA_CURTA).replace(", ", "\n")
        add(Aviso(quando, "Próxima avaliação", "${p.nome} de ${nomes[p.disciplinaId]} · ${emDias(p.data!!, hoje)}") { abrirMateria(p.disciplinaId) })
    }
    if (estudo.isNotEmpty()) add(Aviso("hoje\n${estudo.sumOf { it.second }} h", "Estudo de hoje", estudo.joinToString(" · ") { (m, h) -> "$h h ${abreviarNome(m)}" }) { abrir("estudo") })
    val passadas = pendentes.filter { it.data!! < hoje }
    if (passadas.isNotEmpty()) add(Aviso(dia(passadas.maxOf { it.data!! }), "Pendências",
        if (passadas.size == 1) "1 avaliação já passou e está sem nota" else "${passadas.size} avaliações já passaram e estão sem nota") { abrir("lancar") })
}

/** Quais avisos já foram vistos nesta abertura do app: o sininho só mostra número para os que ainda não. */
object AvisosVistos {
    private var vistos by mutableStateOf(emptySet<String>())
    private fun chave(a: Aviso) = "${a.titulo}|${a.texto}"
    fun novos(avisos: List<Aviso>) = avisos.filter { chave(it) !in vistos }
    fun marcar(avisos: List<Aviso>) { vistos = vistos + avisos.map(::chave) }
}

/** Botão redondo só com ícone, do topo da tela inicial. */
@Composable
fun BotaoIcone(icone: ImageVector, descricao: String, tamanho: Int = 38, fundo: Color = MaterialTheme.colorScheme.surfaceContainer, clique: () -> Unit) {
    Box(Modifier.size(tamanho.dp).clip(CircleShape).background(fundo).clickable(onClick = clique), contentAlignment = Alignment.Center) {
        Icon(icone, descricao, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Sininho com a contagem dos avisos novos. */
@Composable
fun BotaoSino(novos: Int, abrir: () -> Unit, fundo: Color = Color.Transparent) {
    val c = MaterialTheme.colorScheme
    Box {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(fundo).clickable(onClick = abrir)
                .semantics { contentDescription = if (novos > 0) "Notificações, $novos novas" else "Notificações" },
            contentAlignment = Alignment.Center,
        ) { Icon(Icones.Sino, null, Modifier.size(20.dp), tint = if (novos > 0) c.onSurface else c.onSurfaceVariant) }
        if (novos > 0) Box(
            Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).background(c.background, CircleShape).padding(2.dp).background(Color(0xFFFF5C5C), CircleShape)
                .defaultMinSize(18.dp, 18.dp).padding(horizontal = 5.dp),
            contentAlignment = Alignment.Center,
        ) { Text("$novos", color = Color.White, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/** Painel "Notificações". [lembretes] nulo esconde a chave (no PC não há lembretes); [extra] entra entre os avisos e a chave. */
@Composable
fun PainelAvisos(avisos: List<Aviso>, hoje: LocalDate, lembretes: Boolean?, mudarLembretes: (Boolean) -> Unit, fechar: () -> Unit, extra: @Composable ColumnScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val novos = remember { AvisosVistos.novos(avisos).also { AvisosVistos.marcar(avisos) } }
    Dialog(fechar, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 500.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(c.background)) {
            Row(
                Modifier.fillMaxWidth().background(Brush.linearGradient(0f to c.primary.copy(alpha = 0.45f), 0.7f to Color.Transparent)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(14.dp).drawBehind { drawCircle(Brush.radialGradient(listOf(c.primary.copy(alpha = 0.6f), Color.Transparent), radius = size.width), size.width) }.background(c.primary, CircleShape))
                Text("Notificações", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Button(fechar, contentPadding = PaddingValues(horizontal = 16.dp), colors = ButtonDefaults.buttonColors(containerColor = c.surfaceContainerLowest, contentColor = c.onSurface)) { Text("Fechar") }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surfaceContainer).padding(vertical = 4.dp)) {
                    Text("Hoje, " + hoje.format(DATA_CURTA), Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    if (avisos.isEmpty()) Text("Nenhum aviso por enquanto.", Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    avisos.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = c.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().clickable { fechar(); a.abrir() }.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(a.quando, Modifier.width(50.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant)
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(a.titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    if (a in novos) Box(Modifier.size(7.dp).background(c.primary, CircleShape))
                                }
                                Text(a.texto, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = c.onSurfaceVariant)
                        }
                    }
                }
                extra()
                if (lembretes != null) Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(c.surfaceContainerHighest), contentAlignment = Alignment.Center) { Icon(Icones.Sino, null, Modifier.size(17.dp), tint = c.primary) }
                    Column(Modifier.weight(1f)) {
                        Text("Lembretes", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("3 dias e 1 dia antes de cada avaliação", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Switch(lembretes, mudarLembretes)
                }
            }
        }
    }
}
