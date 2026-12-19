package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.drawText
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.Desempenho
import br.ufes.appufes.dominio.EventosAgenda
import br.ufes.appufes.dominio.Ics
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.ui.telas.*
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

private fun corNota(v: BigDecimal) = when {
    v < BigDecimal(5) -> Etiquetas.vermelho
    v < BigDecimal(7) -> Etiquetas.amarelo
    else -> Etiquetas.verde
}

@Composable
private fun Barra(fracao: Float, cor: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(fracao.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(cor))
    }
}

/** CR de cada semestre (e o acumulado até ele) e aproveitamento por tipo de avaliação. */
@Composable
fun PainelDesempenho(banco: BancoPc) {
    val semestres by banco.semestres().todos().collectAsState(initial = emptyList())
    val disciplinas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val avaliacoes by banco.avaliacoes().todas().collectAsState(initial = emptyList())
    CardApp {
        val acumuladas = mutableListOf<MotorCR.Tentativa>()
        val linhas = semestres.sortedBy { it.nome }.mapNotNull { s ->
            val t = disciplinas.filter { it.semestreId == s.id }.mapNotNull(::tentativaCr)
            if (t.isEmpty()) return@mapNotNull null
            acumuladas += t
            Triple(s.nome, MotorCR.calcular(t)!!, MotorCR.calcular(acumuladas)!!)
        }
        if (linhas.isEmpty()) Text("Sem notas finais ainda. Lance as notas ou importe o histórico.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            GraficoCr(linhas)
            if (linhas.size >= 2) {
                val (ultimo, penultimo) = linhas[linhas.lastIndex] to linhas[linhas.lastIndex - 1]
                val dif = ultimo.third.setScale(2, RoundingMode.DOWN) - penultimo.third.setScale(2, RoundingMode.DOWN)
                val melhor = linhas.maxBy { it.second }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Etiqueta("Acumulado ${crTexto(ultimo.third)}" + if (dif.signum() != 0) " (${if (dif.signum() > 0) "+" else ""}${dif.toPlainString().replace('.', ',')})" else "",
                        if (dif.signum() >= 0) Etiquetas.verde else Etiquetas.vermelho)
                    Etiqueta("Melhor: ${melhor.first} (${crTexto(melhor.second)})", Etiquetas.azul)
                }
            }
        }
        val porTipo = Desempenho.porTipo(avaliacoes.mapNotNull { a -> a.nota?.let { Desempenho.Nota(a.tipo, it, a.notaMaxima) } })
        if (porTipo.isNotEmpty()) {
            Text("Aproveitamento por tipo (nota ÷ valor, só corrigidas)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            porTipo.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${p.tipo.rotulo} (${p.quantidade})", Modifier.width(150.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    Box(Modifier.weight(1f)) { Barra(p.percentual.toFloat() / 100f, corNota(p.percentual.divide(BigDecimal.TEN))) }
                    Text(p.percentual.toPlainString().replace('.', ',') + "%", Modifier.width(56.dp), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Meta de CR: média que você precisa nos próximos créditos. A meta fica salva no aparelho. */
@Composable
fun PainelMetaCr(banco: BancoPc, creditosPlanejados: Int) {
    val prefs = remember { java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/metas") }
    val disciplinas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    var meta by remember { mutableStateOf(prefs.get("meta_cr", "")) }
    var creditos by remember(creditosPlanejados) { mutableStateOf(if (creditosPlanejados > 0) creditosPlanejados.toString() else "") }
    val tentativas = disciplinas.mapNotNull(::tentativaCr)
    val cr = MotorCR.calcular(tentativas)
    val metaBd = lerDecimal(meta).getOrNull()?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal.TEN }
    val c = creditos.trim().toIntOrNull()?.takeIf { it > 0 }
    CardApp {
        Text("Meta de CR", style = MaterialTheme.typography.titleMedium)
        Text("CR atual ${crTexto(cr)}", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(meta, { meta = it; prefs.put("meta_cr", it) }, label = { Text("Meta") },
                isError = meta.isNotBlank() && metaBd == null, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(creditos, { creditos = it }, label = { Text("Próximos créditos") },
                isError = creditos.isNotBlank() && c == null, singleLine = true, modifier = Modifier.weight(1f))
        }
        if (creditosPlanejados > 0) Text("Créditos do plano de matrícula: $creditosPlanejados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val precisa = if (metaBd != null && c != null) MotorCR.mediaParaMeta(tentativas, metaBd, c) else null
        when {
            precisa == null -> Text("Digite a meta (até 10) e quantos créditos você vai cursar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            precisa > BigDecimal.TEN -> Text("Inalcançável nesses $c créditos: precisaria de média ${formatarNota(precisa)}.", color = Etiquetas.vermelho, fontWeight = FontWeight.SemiBold)
            precisa <= BigDecimal.ZERO -> Text("Meta garantida com qualquer nota nesses $c créditos.", color = Etiquetas.verde, fontWeight = FontWeight.SemiBold)
            else -> Text("Precisa de média ${formatarNota(precisa)} nesses $c créditos (projeção).", color = if (precisa > BigDecimal(9)) Etiquetas.amarelo else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Exporta o boletim em PDF e as avaliações com data em .ics, no lugar que você escolher. */
@Composable
fun PainelExportar(banco: BancoPc) {
    val escopo = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    fun salvar(sugestao: String, o: String, gravar: suspend (File) -> Unit) = escopo.launch {
        val d = withContext(Dispatchers.IO) { FileDialog(null as java.awt.Frame?, "Salvar $o", FileDialog.SAVE).apply { file = sugestao; isVisible = true } }
        val nome = d.file ?: return@launch
        aviso = if (runCatching { withContext(Dispatchers.IO) { gravar(File(d.directory, nome)) } }.isSuccess) "$o salvo" else "Não deu para salvar o $o"
    }
    CardApp {
        Text("Exportar", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { salvar("boletim-${LocalDate.now()}.pdf", "boletim") { BoletimPc.gravar(banco, it) } }) { Text("Boletim (PDF)") }
            OutlinedButton(onClick = {
                salvar("avaliacoes.ics", "calendário") { f ->
                    val nomes = banco.disciplinas().todas().associate { it.id to it.nome }
                    val provas = banco.avaliacoes().todas().first().filter { it.data != null && it.disciplinaId in nomes }
                        .map { EventosAgenda.Prova(nomes.getValue(it.disciplinaId), it.nome, it.tipo.rotulo, it.data!!, it.observacoes) }
                    f.writeBytes(Ics.gerar(provas).toByteArray())
                }
            }) { Text("Avaliações (.ics)") }
        }
        aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Text("O .ics leva as avaliações com data e abre em qualquer agenda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Evolução do CR: barras finas com o CR de cada semestre (cor pela faixa) e a linha do acumulado por cima.
 * O eixo começa perto da menor nota para as diferenças aparecerem; a escala fica escrita no canto.
 */
@Composable
private fun GraficoCr(linhas: List<Triple<String, BigDecimal, BigDecimal>>) {
    val medidor = androidx.compose.ui.text.rememberTextMeasurer()
    val corLinha = MaterialTheme.colorScheme.primary
    val corTexto = MaterialTheme.colorScheme.onSurfaceVariant
    val corGrade = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val estilo = MaterialTheme.typography.labelSmall
    val valores = linhas.flatMap { listOf(it.second.toFloat(), it.third.toFloat()) }
    val minimo = (kotlin.math.floor(valores.min()) - 1f).coerceAtLeast(0f)
    val maximo = kotlin.math.ceil(valores.max()).coerceAtMost(10f).coerceAtLeast(minimo + 1f)
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(180.dp)) {
        val baixo = size.height - 22.dp.toPx()
        val topo = 18.dp.toPx()
        fun y(v: Float) = baixo - (v - minimo) / (maximo - minimo) * (baixo - topo)
        val passo = size.width / linhas.size
        // Linhas de grade em cada ponto inteiro.
        var g = minimo
        while (g <= maximo) {
            drawLine(corGrade, androidx.compose.ui.geometry.Offset(0f, y(g)), androidx.compose.ui.geometry.Offset(size.width, y(g)), 1.dp.toPx())
            drawText(medidor, g.toInt().toString(), androidx.compose.ui.geometry.Offset(0f, y(g) - 14.dp.toPx()), estilo.copy(color = corTexto))
            g += 1f
        }
        val pontos = linhas.mapIndexed { i, (nome, sem, acum) ->
            val x = passo * i + passo / 2
            val largura = (passo * 0.35f).coerceAtMost(18.dp.toPx())
            drawRoundRect(
                corNota(sem).copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(x - largura / 2, y(sem.toFloat())),
                androidx.compose.ui.geometry.Size(largura, baixo - y(sem.toFloat())), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
            )
            val rotulo = medidor.measure(nome.takeLast(6), estilo)
            drawText(rotulo, corTexto, androidx.compose.ui.geometry.Offset(x - rotulo.size.width / 2, baixo + 4.dp.toPx()))
            androidx.compose.ui.geometry.Offset(x, y(acum.toFloat())) to acum
        }
        pontos.zipWithNext { a, b -> drawLine(corLinha, a.first, b.first, 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round) }
        pontos.forEach { (p, v) ->
            drawCircle(corLinha, 4.dp.toPx(), p)
            val t = medidor.measure(crTexto(v), estilo)
            drawText(t, corLinha, androidx.compose.ui.geometry.Offset(p.x - t.size.width / 2, p.y - t.size.height - 4.dp.toPx()))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(corLinha))
        Text("acumulado", style = MaterialTheme.typography.labelSmall, color = corTexto)
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(Etiquetas.verde.copy(alpha = 0.55f)))
        Text("CR do semestre", style = MaterialTheme.typography.labelSmall, color = corTexto)
    }
}
