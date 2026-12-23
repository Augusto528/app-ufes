package br.ufes.appufes.ui.telas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.ExtrasDao
import br.ufes.appufes.data.HistoricoDao
import br.ufes.appufes.dominio.AtividadesComplementares
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.PlanoFormatura
import br.ufes.appufes.ui.theme.Etiquetas

/** Uma das partes que somam o curso: obrigatórias, optativas, complementares, estágio e TCC. */
private class Categoria(val chave: String, val nome: String, val cor: Color, val itens: List<CatalogoCurso.Item>, val exigidas: Int, val feitas: Int, val cursando: Int)

private fun horas(n: Int) = "%,d".format(n).replace(',', '.') + " h"
private fun porcento(parte: Int, total: Int) = if (total == 0) "0%" else "%.1f".format(parte * 100.0 / total).replace('.', ',').removeSuffix(",0") + "%"

/** Aba Carga horária, igual no celular e no PC: quanto do curso já foi, por categoria e por semestre da matriz. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaCarga(disciplinas: DisciplinaDao, historico: HistoricoDao, extras: ExtrasDao, importarHistorico: () -> Unit, abrirOptativas: () -> Unit, abrirAtividades: () -> Unit) {
    val minhas by remember(disciplinas) { disciplinas.observarTodas() }.collectAsState(initial = emptyList())
    val marcadas by remember(historico) { historico.concluidas() }.collectAsState(initial = emptyList())
    val atividades by remember(extras) { extras.atividades() }.collectAsState(initial = emptyList())
    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)
    val curso = CatalogoCurso.atual
    val obrigatorias = curso.itens.filter { !it.optativa }
    val estagio = obrigatorias.filter { it.nome.startsWith("Estágio") }
    val tcc = obrigatorias.filter { it.nome.startsWith("Trabalho de Conclusão") }
    fun categoria(chave: String, nome: String, cor: Color, itens: List<CatalogoCurso.Item>, exigidas: Int = itens.sumOf { it.cargaHoraria }) =
        Categoria(chave, nome, cor, itens, exigidas, itens.filter { it.nome in concluidas }.sumOf { it.cargaHoraria }, itens.filter { it.nome in cursando && it.nome !in concluidas }.sumOf { it.cargaHoraria })
    val contam = AtividadesComplementares.resumo(atividades.map { it.categoria to it.horas }).contam
    val categorias = listOf(
        categoria("ob", "Disciplinas obrigatórias", Etiquetas.verde, obrigatorias - estagio.toSet() - tcc.toSet()),
        categoria("op", "Disciplinas optativas", Etiquetas.roxo, curso.itens.filter { it.optativa }, PlanoFormatura.HORAS_OPTATIVAS),
        Categoria("ac", "Atividades complementares", Etiquetas.azul, emptyList(), AtividadesComplementares.MINIMO, contam, 0),
        categoria("es", "Estágio supervisionado", Etiquetas.laranja, estagio),
        categoria("tc", "Trabalho de Conclusão de Curso", Etiquetas.rosa, tcc),
    ).filter { it.exigidas > 0 }
    // O que passa do exigido numa categoria não completa outra.
    val total = categorias.sumOf { it.exigidas }
    val feitas = categorias.sumOf { minOf(it.feitas, it.exigidas) }
    val emCurso = categorias.sumOf { minOf(it.cursando, (it.exigidas - it.feitas).coerceAtLeast(0)) }
    val periodo = minhas.map { it.semestreId }.distinct().size

    PaginaCurso { largo ->
        item {
            val botao = @Composable { Button(importarHistorico) { Text("Importar histórico (PDF)", fontWeight = FontWeight.Bold) } }
            if (largo) CabecalhoTela("Carga horária", "Integralização do curso", botao)
            else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { CabecalhoTela("Carga horária", "Integralização do curso"); botao() }
        }
        item {
            val c = MaterialTheme.colorScheme
            Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.primary).padding(start = 3.dp).background(c.surfaceContainer).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(buildAnnotatedString {
                    val forte = SpanStyle(fontWeight = FontWeight.Bold)
                    append("Seu currículo (${curso.ppc}): "); withStyle(forte) { append(horas(total)) }
                    append(" entre disciplinas e atividades complementares")
                    if (curso.semestresMax > 0) { append(", de "); withStyle(forte) { append("${curso.semestresMin}") }; append(" a no máximo "); withStyle(forte) { append("${curso.semestresMax}") }; append(" períodos") }
                    append(".")
                    if (periodo > 0) { append(" Você está no "); withStyle(forte) { append("${periodo}º") }; append(" período.") }
                }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            val c = MaterialTheme.colorScheme
            CardBrilho {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(porcento(feitas, total), style = MaterialTheme.typography.headlineLarge, fontSize = 48.sp, lineHeight = 52.sp, color = c.primary)
                    Text("${horas(feitas)} de ${horas(total)} concluídas", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                BarraDupla(feitas.toFloat() / total.coerceAtLeast(1), emCurso.toFloat() / total.coerceAtLeast(1), altura = 14)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ItemLegenda("Concluído: ${horas(feitas)}", c.primary)
                    ItemLegenda("Cursando agora: ${horas(emCurso)}" + if (emCurso > 0) " (se passar em tudo, vai a ${porcento(feitas + emCurso, total)})" else "", c.primary.copy(alpha = 0.4f))
                    ItemLegenda("Falta: ${horas(total - feitas - emCurso)}", c.surfaceContainerHighest)
                }
            }
        }
        item {
            BoxWithConstraints {
                val colunas = ((maxWidth + 12.dp) / 202.dp).toInt().coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    categorias.chunked(colunas).forEach { linha ->
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            linha.forEach { k ->
                                CartaoNumero(k.nome, porcento(minOf(k.feitas, k.exigidas), k.exigidas), "${horas(k.feitas)} de ${horas(k.exigidas)}" + if (k.cursando > 0) " · ${horas(k.cursando)} cursando" else "", k.cor, Modifier.weight(1f).fillMaxHeight()) {
                                    BarraDupla(k.feitas.toFloat() / k.exigidas, k.cursando.toFloat() / k.exigidas, k.cor, 8)
                                }
                            }
                            repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        categorias.forEach { k ->
            item(key = k.chave) {
                Pasta(k.nome, "${horas(k.feitas)} / ${horas(k.exigidas)}", k.cor, comecaAberta = k.chave == "ob") {
                    when (k.chave) {
                        "ob" -> k.itens.groupBy { it.periodo }.toSortedMap(compareBy { it ?: 99 }).forEach { (per, l) ->
                            val f = l.count { it.nome in concluidas }
                            val u = l.count { it.nome in cursando && it.nome !in concluidas }
                            // key: abrir um semestre não pode depender da ordem em que os dados chegam.
                            key(per, u > 0) {
                                Pasta("${per}º semestre", "$f de ${l.size} feitas" + if (u > 0) " · $u cursando" else "", if (f == l.size) k.cor else MaterialTheme.colorScheme.onSurfaceVariant, comecaAberta = u > 0, dentro = true) {
                                    l.forEach { ItemCarga(it.nome, it.cargaHoraria, it.nome in concluidas, it.nome in cursando) }
                                }
                            }
                        }
                        "op" -> {
                            val delas = k.itens.filter { it.nome in concluidas || it.nome in cursando }
                            if (delas.isEmpty()) Text("Nenhuma optativa cursada ainda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            delas.forEach { ItemCarga(it.nome, it.cargaHoraria, it.nome in concluidas, it.nome in cursando) }
                            BotaoNeutro(abrirOptativas) { Text("Ver todas as optativas") }
                        }
                        "ac" -> {
                            if (atividades.isEmpty()) Text("Nenhuma atividade registrada ainda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            atividades.forEach { a -> ItemCarga(a.descricao, a.horas, feita = true, cursando = false, etiqueta = AtividadesComplementares.tipo(a.categoria)?.eixo.let { (it?.rotulo ?: "Sem tipo") to corEixo(it) }) }
                            BotaoNeutro(abrirAtividades) { Text("Abrir Atividades") }
                        }
                        else -> k.itens.forEach { ItemCarga(it.nome, it.cargaHoraria, it.nome in concluidas, it.nome in cursando) }
                    }
                }
            }
        }
        item { Folga() }
    }
}

/** Cor de cada eixo das atividades complementares; cinza para as que ainda não têm tipo. */
fun corEixo(e: AtividadesComplementares.Eixo?): Color = when (e) {
    AtividadesComplementares.Eixo.ENSINO -> Etiquetas.azul
    AtividadesComplementares.Eixo.PESQUISA -> Etiquetas.roxo
    AtividadesComplementares.Eixo.EXTENSAO -> Etiquetas.amarelo
    AtividadesComplementares.Eixo.OUTROS -> Etiquetas.rosa
    null -> Color.Gray
}

/** Card pequeno com um número colorido e, se houver, uma barra embaixo dele. */
@Composable
fun CartaoNumero(rotulo: String, valor: String, detalhe: String, cor: Color, modifier: Modifier = Modifier, barra: (@Composable () -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(c.surfaceContainer).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.headlineMedium, fontSize = 32.sp, color = cor)
        barra?.invoke()
        Text(detalhe, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
    }
}

/** Pasta que abre e fecha, com o conteúdo embaixo. [dentro] é a pasta de uma pasta. */
@Composable
private fun Pasta(nome: String, resumo: String, cor: Color, comecaAberta: Boolean, dentro: Boolean = false, conteudo: @Composable () -> Unit) {
    var aberta by rememberSaveable(nome) { mutableStateOf(comecaAberta) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(if (dentro) 4.dp else 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (dentro) c.surfaceContainerHigh else c.surfaceContainer).clickable { aberta = !aberta }.padding(horizontal = 14.dp, vertical = if (dentro) 10.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Folder, null, Modifier.size(19.dp), tint = cor)
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(nome) }
                withStyle(SpanStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = c.onSurfaceVariant)) { append("  $resumo") }
            }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Icon(if (aberta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberta) "Recolher" else "Abrir")
        }
        if (aberta) Column(
            if (dentro) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surfaceContainer.copy(alpha = 0.55f)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (dentro) 2.dp else 8.dp),
        ) { conteudo() }
    }
}

@Composable
private fun ItemCarga(nome: String, carga: Int, feita: Boolean, cursando: Boolean, etiqueta: Pair<String, Color>? = null) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(if (feita) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, if (feita) "Concluída" else "Pendente", Modifier.size(22.dp), tint = if (feita) c.primary else c.onSurfaceVariant)
        // Riscado só no que é matéria já aprovada.
        val riscado = feita && etiqueta == null
        Text(nome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (riscado) c.onSurfaceVariant else c.onSurface, textDecoration = if (riscado) TextDecoration.LineThrough else null)
        when {
            etiqueta != null -> Etiqueta(etiqueta.first, etiqueta.second)
            feita -> Etiqueta("aprovada", Etiquetas.verde)
            cursando -> Etiqueta("cursando", Etiquetas.amarelo)
        }
        Text("$carga h", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = c.onSurfaceVariant)
    }
}
