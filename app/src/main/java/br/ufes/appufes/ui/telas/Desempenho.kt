package br.ufes.appufes.ui.telas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.data.AvaliacaoDao
import br.ufes.appufes.data.CategoriaDao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.Desempenho
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.flowOf

/** Mesma regra do card do CR: só disciplinas com resultado (reprovação por falta entra com 0). */
fun tentativaCr(d: Disciplina): MotorCR.Tentativa? =
    if (d.contaNoCr && (d.notaFinal != null || d.situacao == SituacaoDisciplina.REPROVADO_FALTA)) MotorCR.Tentativa(d.notaFinal ?: BigDecimal.ZERO, d.creditos) else null

/** CR exibido: truncado em 2 casas, como no histórico oficial. */
fun crTexto(v: BigDecimal?) = v?.setScale(2, RoundingMode.DOWN)?.toPlainString()?.replace('.', ',') ?: "—"


/** Meta de CR de cada semestre, guardada pelo aparelho (o PC não passa: a meta some). [ler] devolve o texto digitado ("" = sem meta). */
class MetasCr(val ler: (semestreId: Long) -> String, val gravar: (semestreId: Long, texto: String) -> Unit)

/** Aba Desempenho, igual no celular e no PC. [boletim] é o botão de baixar o PDF, que é de cada aparelho. */
@Composable
fun TelaDesempenho(semestres: SemestreDao, disciplinas: DisciplinaDao, avaliacoes: AvaliacaoDao, categorias: CategoriaDao, boletim: @Composable () -> Unit, simular: () -> Unit, metas: MetasCr? = null) {
    val sems by remember(semestres) { semestres.todos() }.collectAsState(initial = emptyList())
    val todas by remember(disciplinas) { disciplinas.observarTodas() }.collectAsState(initial = emptyList())
    val notas by remember(avaliacoes) { avaliacoes.todas() }.collectAsState(initial = emptyList())
    val atual = sems.firstOrNull { it.atual }
    var parte by rememberSaveable { mutableIntStateOf(0) }
    val soAtual = parte == 1 && atual != null
    val cats by remember(atual?.id) { atual?.let { categorias.doSemestre(it.id) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val pontos by remember(atual?.id) { atual?.let { categorias.extrasDoSemestre(it.id) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())

    val vistas = if (soAtual) todas.filter { it.semestreId == atual!!.id } else todas
    val idsVistas = vistas.map { it.id }.toSet()
    val finais = vistas.filter { it.notaFinal != null }.sortedByDescending { it.notaFinal }
    val cores = coresDasMaterias(todas.filter { it.notaFinal != null }.map { it.id })
    // CR de cada semestre com resultado e o acumulado até ele.
    val acumuladas = mutableListOf<MotorCR.Tentativa>()
    val linhas = sems.sortedBy { it.nome }.mapNotNull { s ->
        val t = todas.filter { it.semestreId == s.id }.mapNotNull(::tentativaCr)
        if (t.isEmpty()) return@mapNotNull null
        acumuladas += t
        PontoCr(s.id, s.nome, MotorCR.calcular(t)!!, MotorCR.calcular(acumuladas)!!)
    }

    PaginaCurso { largo ->
        val escolha = @Composable { if (atual != null) Segmentos(listOf("Todos os semestres", atual.nome), parte, Modifier.width(if (largo) 290.dp else 262.dp)) { parte = it } }
        item {
            if (largo) CabecalhoTela("Desempenho", "Seu histórico", escolha)
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { CabecalhoTela("Desempenho", "Seu histórico"); escolha() }
        }
        item {
            if (soAtual) {
                // Parcial: a nota final, ou a média do que já foi corrigido. Matéria sem nota fica fora.
                val parciais = vistas.filter { !it.arquivada && (it.contaNoCr || it.situacao == SituacaoDisciplina.CURSANDO) }.mapNotNull { d ->
                    (d.notaFinal ?: MotorNotas.calcular(notas.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, cats, pontos)).mediaParcial)?.let { d to it }
                }
                val cr = MotorCR.calcular(parciais.filter { it.first.creditos > 0 }.map { (d, n) -> MotorCR.Tentativa(n, d.creditos) })
                Destaque("CR de ${atual!!.nome} (parcial)", cr?.let(::formatarNota) ?: "—", null, media(parciais.map { it.second }), vistas.count { it.situacao == SituacaoDisciplina.APROVADO }, largo)
                if (metas != null) MetaDoSemestre(atual.nome, metas.ler(atual.id), cr) { metas.gravar(atual.id, it) }
            } else {
                val dif = if (linhas.size < 2) null else linhas.last().acumulado.setScale(2, RoundingMode.DOWN) - linhas[linhas.lastIndex - 1].acumulado.setScale(2, RoundingMode.DOWN)
                Destaque("CR acumulado", crTexto(linhas.lastOrNull()?.acumulado), dif, media(finais.mapNotNull { it.notaFinal }), vistas.count { it.situacao == SituacaoDisciplina.APROVADO }, largo)
            }
        }
        if (!soAtual) item {
            CardApp {
                Text("Evolução do CR", style = MaterialTheme.typography.titleMedium)
                if (linhas.isEmpty()) Text("Sem notas finais ainda. Lance as notas ou importe o histórico.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else GraficoCr(linhas, largo)
                // Meta de cada semestre ao lado do CR que saiu.
                if (metas != null) linhas.forEach { l ->
                    val m = lerDecimal(metas.ler(l.semestreId)).getOrNull() ?: return@forEach
                    val bateu = l.cr.setScale(2, RoundingMode.DOWN) >= m
                    Text("${l.nome}: meta ${formatarNota(m)} · CR ${crTexto(l.cr)} ${if (bateu) "✓" else "(faltou ${crTexto(m - l.cr)})"}", style = MaterialTheme.typography.bodySmall, color = if (bateu) Etiquetas.verde else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            val maior = finais.firstOrNull()
            Secao("Notas finais", if (maior == null) "Nenhuma matéria fechada ainda" else plural(finais.size, "matéria") + " · maior: ${maior.nome} (${formatarNota(maior.notaFinal!!)})") {
                var modo by rememberSaveable { mutableIntStateOf(0) }
                when {
                    maior == null -> Text("Quando as matérias fecharem, as notas aparecem aqui.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    soAtual -> Notas(finais, cores, largo)
                    else -> {
                        Segmentos(listOf("Por semestre", "Ranking"), modo, Modifier.width(230.dp), MaterialTheme.colorScheme.surfaceContainerHigh) { modo = it }
                        if (modo == 1) Notas(finais, cores, largo) { d -> sems.firstOrNull { it.id == d.semestreId }?.nome }
                        else sems.sortedByDescending { it.nome }.forEach { s ->
                            val delas = finais.filter { it.semestreId == s.id }
                            if (delas.isNotEmpty()) key(s.id) {
                                Secao(s.nome, plural(delas.size, "matéria") + (linhas.firstOrNull { it.semestreId == s.id }?.let { " · CR ${crTexto(it.cr)}" } ?: ""), dentro = true) { Notas(delas, cores, largo) }
                            }
                        }
                    }
                }
            }
        }
        item {
            val porTipo = Desempenho.porTipo(notas.filter { it.disciplinaId in idsVistas }.mapNotNull { a -> a.nota?.let { Desempenho.Nota(a.tipo, it, a.notaMaxima) } })
            fun pct(p: Desempenho.PorTipo) = p.percentual.toPlainString().replace('.', ',').removeSuffix(",0") + "%"
            Secao("Onde você vai melhor", porTipo.firstOrNull()?.let { "Melhor em: ${it.tipo.rotulo.lowercase()} (${pct(it)})" } ?: "Nenhuma avaliação corrigida ainda") {
                if (porTipo.isNotEmpty()) Text("Nota ÷ valor, só das avaliações corrigidas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                porTipo.forEach { p -> LinhaBarra(p.tipo.rotulo, "${p.quantidade}", pct(p), p.percentual.toFloat() / 100f, MaterialTheme.colorScheme.primary, largo) }
                if (finais.isNotEmpty()) Faixas(finais.mapNotNull { it.notaFinal })
            }
        }
        item {
            Secao("Boletim e cálculo do CR", "Baixar o boletim e ver como a conta é feita") {
                Text(
                    "CR = soma de (nota final × créditos) ÷ soma dos créditos, conforme o Regimento Geral da UFES. A nota final é a média, ou (média + prova final) ÷ 2 quando há prova final.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                boletim()
            }
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(simular) { Text("Para onde vai o seu CR? Simular o próximo semestre\u00a0→", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
            }
        }
        item { Folga() }
    }
}

private class PontoCr(val semestreId: Long, val nome: String, val cr: BigDecimal, val acumulado: BigDecimal)

private fun media(l: List<BigDecimal>) = if (l.isEmpty()) "—" else l.reduce(BigDecimal::add).divide(BigDecimal(l.size), 1, RoundingMode.HALF_UP).toPlainString().replace('.', ',')

/** Meta de CR do semestre: campo e quanto falta para chegar nela (com o CR parcial de agora). */
@Composable
private fun MetaDoSemestre(nome: String, salva: String, cr: BigDecimal?, gravar: (String) -> Unit) {
    var texto by remember(nome) { mutableStateOf(salva) }
    val meta = lerDecimal(texto).getOrNull()?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal.TEN }
    CardApp {
        Text("Meta de CR de $nome", style = MaterialTheme.typography.titleMedium)
        androidx.compose.material3.OutlinedTextField(texto, { texto = it; gravar(it) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Meta (até 10)") }, isError = texto.isNotBlank() && meta == null)
        when {
            meta == null || cr == null -> Text("Digite a meta do semestre; o CR parcial aparece quando houver notas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            cr >= meta -> Text("Meta atingida por enquanto: CR parcial ${formatarNota(cr)}.", color = Etiquetas.verde, fontWeight = FontWeight.SemiBold)
            else -> Text("CR parcial ${formatarNota(cr)}: faltam ${formatarNota(meta - cr)} para a meta.", fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Cartão do topo: o CR em destaque e, ao lado, a média das notas e quantas aprovações. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Destaque(rotulo: String, cr: String, variacao: BigDecimal?, media: String, aprovacoes: Int, largo: Boolean) {
    val c = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(0f to c.primary.copy(alpha = 0.18f).compositeOver(c.background), 0.6f to c.background)).padding(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(16.dp), itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rotulo, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, color = c.onSurfaceVariant)
            Text(cr, style = MaterialTheme.typography.headlineLarge, fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.ExtraBold, color = c.primary)
            if (variacao != null && variacao.signum() != 0) {
                val subiu = variacao.signum() > 0
                Text("${if (subiu) "▲" else "▼"} ${variacao.abs().toPlainString().replace('.', ',')} no último semestre", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (subiu) Etiquetas.verde else Etiquetas.vermelho)
            }
        }
        Row(if (largo) Modifier else Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            listOf(media to "média das notas", "$aprovacoes" to if (aprovacoes == 1) "aprovação" else "aprovações").forEach { (v, t) ->
                Column(horizontalAlignment = if (largo) Alignment.End else Alignment.Start) {
                    Text(v, style = MaterialTheme.typography.headlineMedium, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text(t, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
        }
    }
}

/** Linha suave com o CR de cada semestre. Tocar num semestre (ou passar o mouse) mostra também o acumulado até ele. */
@Composable
private fun GraficoCr(linhas: List<PontoCr>, largo: Boolean) {
    val c = MaterialTheme.colorScheme
    val medidor = rememberTextMeasurer()
    val estilo = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold)
    val valores = linhas.map { it.cr.toFloat() }
    val baixo = valores.min() - 0.8f
    val alto = valores.max() + 0.5f
    var tocado by remember(linhas.size) { mutableStateOf<Int?>(null) }
    var comMouse by remember(linhas.size) { mutableStateOf<Int?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val coluna = maxWidth / linhas.size
        Column {
            Canvas(Modifier.fillMaxWidth().height(if (largo) 250.dp else 220.dp)) {
                val topo = 30.dp.toPx()
                val p = valores.mapIndexed { i, v -> Offset(size.width * (i + 0.5f) / valores.size, topo + (size.height - topo) * (1 - (v - baixo) / (alto - baixo))) }
                val linha = Path().apply {
                    moveTo(p[0].x, p[0].y)
                    for (k in 1..p.lastIndex) {
                        val a = p[maxOf(k - 2, 0)]; val b = p[k - 1]; val d = p[k]; val e = p[minOf(k + 1, p.lastIndex)]
                        cubicTo(b.x + (d.x - a.x) / 6, b.y + (d.y - a.y) / 6, d.x - (e.x - b.x) / 6, d.y - (e.y - b.y) / 6, d.x, d.y)
                    }
                }
                val area = Path().apply { addPath(linha); lineTo(p.last().x, size.height); lineTo(p[0].x, size.height); close() }
                drawPath(area, Brush.verticalGradient(listOf(c.primary.copy(alpha = 0.35f), Color.Transparent), topo, size.height))
                drawPath(linha, c.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                p.forEachIndexed { i, o ->
                    if (i == p.lastIndex) {
                        drawCircle(c.primary.copy(alpha = 0.25f), 12.dp.toPx(), o); drawCircle(c.primary, 7.dp.toPx(), o)
                    } else {
                        drawCircle(c.primary, 5.dp.toPx(), o); drawCircle(c.surfaceContainer, 2.5.dp.toPx(), o)
                    }
                    val t = medidor.measure(crTexto(linhas[i].cr), estilo)
                    drawText(t, if (valores[i] == valores.max()) c.primary else c.onSurface, Offset(o.x - t.size.width / 2, o.y - t.size.height - 10.dp.toPx()))
                }
            }
            Row(Modifier.padding(top = 10.dp)) {
                // Muitos semestres: "26/1" no lugar de "2026/1", para os nomes não se encostarem.
                linhas.forEach { Text(if (coluna < 52.dp) it.nome.removePrefix("20") else it.nome, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1) }
            }
        }
        Row(Modifier.fillMaxWidth().height(if (largo) 250.dp else 220.dp)) {
            linhas.forEachIndexed { i, l ->
                val mouse = remember { MutableInteractionSource() }
                val emCima by mouse.collectIsHoveredAsState()
                LaunchedEffect(emCima) { if (emCima) comMouse = i else if (comMouse == i) comMouse = null }
                Box(Modifier.weight(1f).fillMaxHeight().hoverable(mouse).clickable(mouse, indication = null) { tocado = if (tocado == i) null else i }
                    .semantics { contentDescription = "${l.nome}: CR do semestre ${crTexto(l.cr)}, acumulado ${crTexto(l.acumulado)}" })
            }
        }
        (comMouse ?: tocado)?.let { i ->
            val l = linhas[i]
            val largura = 172.dp
            Column(
                Modifier.offset((coluna * i + coluna / 2 - largura / 2).coerceIn(0.dp, maxOf(0.dp, maxWidth - largura))).width(largura).clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(l.nome, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.primary)
                listOf("CR do semestre" to l.cr, "CR acumulado" to l.acumulado).forEach { (t, v) ->
                    Row { Text(t, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant); Text(crTexto(v), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun Notas(l: List<Disciplina>, cores: Map<Long, Color>, largo: Boolean, ondeFoi: (Disciplina) -> String? = { null }) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    l.forEach { d ->
        val n = d.notaFinal!!
        LinhaBarra(d.nome, ondeFoi(d), formatarNota(n), n.toFloat() / 10f, cores[d.id] ?: MaterialTheme.colorScheme.primary, largo, if (n < BigDecimal(5)) Etiquetas.vermelho else MaterialTheme.colorScheme.onSurface)
    }
}

/** Nome, barra e valor: numa linha só em tela larga; no celular a barra fica embaixo. */
@Composable
private fun LinhaBarra(nome: String, detalhe: String?, valor: String, fracao: Float, cor: Color, largo: Boolean, corValor: Color = MaterialTheme.colorScheme.onSurface) {
    val c = MaterialTheme.colorScheme
    val texto = buildAnnotatedString {
        append(nome)
        if (detalhe != null) withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.onSurfaceVariant)) { append("  $detalhe") }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(texto, Modifier.weight(1.3f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (largo) Box(Modifier.weight(2f)) { BarraDupla(fracao, 0f, cor, 10) }
            Text(valor, Modifier.width(54.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = corValor, textAlign = TextAlign.End, maxLines = 1)
        }
        if (!largo) BarraDupla(fracao, 0f, cor, 10)
    }
}

/** Quantas notas finais caem em cada faixa. */
@Composable
private fun Faixas(notas: List<BigDecimal>) {
    val c = MaterialTheme.colorScheme
    val nomes = listOf("9 a 10", "8 a 9", "7 a 8", "5 a 7", "até 5")
    val contas = notas.groupingBy { n -> listOf(9, 8, 7, 5).indexOfFirst { n >= BigDecimal(it) }.let { if (it < 0) 4 else it } }.eachCount()
    val faixas = nomes.mapIndexed { i, t -> t to (contas[i] ?: 0) }
    val maior = faixas.maxOf { it.second }.coerceAtLeast(1)
    Text("Notas finais por faixa", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        faixas.forEach { (t, n) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$n", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Box(Modifier.fillMaxWidth().height(90.dp).clip(MaterialTheme.shapes.small).background(c.surfaceContainerHigh), contentAlignment = Alignment.BottomCenter) {
                    if (n > 0) Box(Modifier.fillMaxWidth(0.6f).height((90f * n / maior).dp).background(c.primary, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)))
                }
                Text(t, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
