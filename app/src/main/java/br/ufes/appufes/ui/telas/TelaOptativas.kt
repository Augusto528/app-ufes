package br.ufes.appufes.ui.telas

import androidx.compose.runtime.remember

import androidx.compose.material3.CircularProgressIndicator

import androidx.compose.material3.DropdownMenuItem

import androidx.compose.material3.DropdownMenu

import androidx.compose.material3.IconToggleButton

import androidx.compose.material3.IconButton

import androidx.compose.material3.OutlinedTextField

import androidx.compose.material.icons.automirrored.outlined.Sort

import androidx.compose.material.icons.filled.CheckCircle

import androidx.compose.material.icons.outlined.CheckCircle

import androidx.compose.material.icons.outlined.Close

import androidx.compose.material.icons.outlined.SearchOff

import androidx.compose.material.icons.outlined.Search

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.horizontalScroll

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Concluida
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.CatalogoCurso.Acesso
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.launch

/**
 * Optativas da matriz (planilha Optativas): linha de formação, o que você já cursou e se os pré-requisitos estão cumpridos.
 * Concluídas = aprovadas no app (inclui as notas da planilha Controle) + marcadas "Já cursei".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaOptativas(banco: BancoApp, embutida: Boolean = false) {
    val escopo = rememberCoroutineScope()
    val minhas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val marcadas by banco.historico().concluidas().collectAsState(initial = emptyList())
    var linha by rememberSaveable { mutableStateOf<String?>(null) }
    var filtro by rememberSaveable { mutableStateOf("TODAS") }
    var ordem by rememberSaveable { mutableStateOf("AZ") }
    var busca by rememberSaveable { mutableStateOf("") }
    var menuOrdem by remember { mutableStateOf(false) }

    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)

    val optativas = CatalogoCurso.itens.filter { it.optativa }
    val info = optativas.associateWith { CatalogoCurso.acesso(it, concluidas, cursando) }
    fun situacao(o: CatalogoCurso.Item) = when {
        o.nome in concluidas -> 4
        o.nome in cursando -> 3
        else -> info.getValue(o).first.ordinal // PODE 0, APOS_SEMESTRE 1, TRAVADO 2
    }
    val termo = busca.trim().lowercase()
    val visiveis = optativas.filter { o ->
        (linha == null || linha in o.siglasLinhas) &&
            (termo.isEmpty() || o.nome.lowercase().contains(termo) || (o.codigo ?: "").lowercase().contains(termo)) &&
            when (filtro) {
                "PODE" -> situacao(o) == 0
                "PROXIMO" -> situacao(o) == 1
                "TRAVADO" -> situacao(o) == 2
                "CURSANDO" -> situacao(o) == 3
                "FEITAS" -> situacao(o) == 4
                else -> true
            }
    }.let { l ->
        when (ordem) {
            "CR" -> l.sortedWith(compareByDescending<CatalogoCurso.Item> { it.creditos }.thenBy { it.nome })
            "SIT" -> l.sortedWith(compareBy({ situacao(it) }, { it.nome }))
            else -> l.sortedBy { it.nome }
        }
    }
    val feitas = optativas.filter { it.nome in concluidas }
    val emCurso = optativas.filter { it.nome in cursando }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(300.dp),
        modifier = if (embutida) Modifier.fillMaxSize() else Modifier.fillMaxSize().fundoTela(Etiquetas.roxo).statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { TituloTela("Optativas", "${optativas.size} na matriz · ${optativas.count { situacao(it) == 0 }} liberadas agora") }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CardApp {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NumeroGrande("${feitas.sumOf { it.cargaHoraria }} h", "concluídas · ${plural(feitas.sumOf { it.creditos }, "crédito")}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    NumeroGrande("${emCurso.sumOf { it.cargaHoraria }} h", "cursando", modifier = Modifier.weight(1f))
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(
                busca, { busca = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                placeholder = { Text("Buscar por nome ou código") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (busca.isNotEmpty()) IconButton(onClick = { busca = "" }) { Icon(Icons.Outlined.Close, "Limpar") } },
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TODAS" to "Todas", "PODE" to "Pode fazer", "PROXIMO" to "Próximo período", "TRAVADO" to "Travadas", "CURSANDO" to "Cursando", "FEITAS" to "Já cursei")
                        .forEach { (k, r) -> FilterChip(selected = filtro == k, onClick = { filtro = k }, label = { Text(r) }) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CatalogoCurso.LINHAS.forEach { (sigla, nome) ->
                        FilterChip(selected = linha == sigla, onClick = { linha = if (linha == sigla) null else sigla }, label = { Text(nome) },
                            leadingIcon = { Text("●", color = corDaLinha(sigla)) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plural(visiveis.size, "matéria"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Box {
                        TextButton(onClick = { menuOrdem = true }) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, null)
                            Text("  " + when (ordem) { "CR" -> "Créditos"; "SIT" -> "Situação"; else -> "A–Z" })
                        }
                        DropdownMenu(menuOrdem, { menuOrdem = false }) {
                            listOf("AZ" to "A–Z", "CR" to "Créditos", "SIT" to "Situação").forEach { (k, r) ->
                                DropdownMenuItem(text = { Text(r) }, onClick = { ordem = k; menuOrdem = false })
                            }
                        }
                    }
                }
            }
        }
        if (visiveis.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            EstadoVazio(Icons.Outlined.SearchOff, "Nenhuma optativa com esses filtros.") {
                TextButton(onClick = { filtro = "TODAS"; linha = null; busca = "" }) { Text("Limpar filtros") }
            }
        }
        items(visiveis, key = { it.codigo ?: it.nome }) { o ->
            val (estado, faltam) = info.getValue(o)
            val podeMarcar = o.nome !in concluidas || o.nome in marcadas // aprovada no app não tem "Já cursei"
            CardApp {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // Linhas fixas (nome 2, etiquetas 1, "Falta" 2) para todos os cards terem a mesma altura.
                        Text(o.nome, style = MaterialTheme.typography.titleMedium, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${o.codigo} · ${plural(o.creditos, "crédito")} · ${o.cargaHoraria} h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (podeMarcar) IconToggleButton(checked = o.nome in marcadas, onCheckedChange = { marcar ->
                        escopo.launch { if (marcar) banco.historico().marcar(Concluida(o.nome)) else banco.historico().desmarcar(o.nome) }
                    }) {
                        Icon(if (o.nome in marcadas) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            if (o.nome in marcadas) "Desmarcar já cursei" else "Marcar já cursei",
                            tint = if (o.nome in marcadas) Etiquetas.verde else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        o.nome in concluidas -> Etiqueta("Cursada", Etiquetas.verde)
                        o.nome in cursando -> Etiqueta("Cursando", Etiquetas.amarelo)
                        estado == Acesso.PODE -> Etiqueta("Pode fazer", Etiquetas.verde)
                        estado == Acesso.APOS_SEMESTRE -> Etiqueta("Próximo período", Etiquetas.azul)
                        else -> Etiqueta("Travada", Etiquetas.vermelho)
                    }
                    o.siglasLinhas.forEach { Etiqueta(CatalogoCurso.LINHAS[it] ?: it, corDaLinha(it)) }
                }
                Text(if (faltam.isNotEmpty() && o.nome !in concluidas) "Falta: ${faltam.joinToString(", ")}" else "",
                    style = MaterialTheme.typography.bodySmall, color = Etiquetas.vermelho, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                br.ufes.appufes.ui.AlgoErrado("${o.nome} (${o.codigo ?: "sem código"})")
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Folga() }
    }
}

/** Progresso do curso pela matriz (obrigatórias e optativas). Fica no topo da aba Curso. */
@Composable
fun CardProgressoCurso(concluidas: Set<String>, cursando: Set<String>) {
    val p = CatalogoCurso.progresso(concluidas, cursando)
    var verFaltando by rememberSaveable { mutableStateOf(false) }
    val fracao = p.creditosObrigatoriosFeitos.toFloat() / p.creditosObrigatoriosTotal.coerceAtLeast(1)
    CardApp {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { fracao }, modifier = Modifier.size(76.dp), strokeWidth = 8.dp, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                Text("${(fracao * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text("Progresso do curso", style = MaterialTheme.typography.titleMedium)
                Text("${p.obrigatoriasFeitas} de ${p.obrigatoriasTotal} obrigatórias · ${p.creditosObrigatoriosFeitos}/${p.creditosObrigatoriosTotal} créditos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Optativas: ${plural(p.creditosOptativosFeitos, "crédito")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.periodosRestantes > 0) Text("Faltam cerca de ${plural(p.periodosRestantes, "período")} depois dos atuais (estimativa pela matriz)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (p.faltando.isNotEmpty()) {
            Text(if (verFaltando) "Ocultar obrigatórias que faltam" else "Ver obrigatórias que faltam (${p.faltando.size})",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { verFaltando = !verFaltando })
            if (verFaltando) p.faltando.groupBy { it.periodo }.forEach { (per, itens) ->
                Text((per?.let { "${it}º período" } ?: "Sem período") + ": " + itens.joinToString(", ") { it.nome }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}


/** Nomes da matriz concluídos (aprovadas, dispensadas ou marcadas "Já cursei") e em curso. */
internal fun situacaoNaMatriz(minhas: List<br.ufes.appufes.data.Disciplina>, marcadas: List<String>): Pair<Set<String>, Set<String>> {
    fun nomeMatriz(nome: String, codigo: String) = CatalogoCurso.buscar(codigo, nome)?.nome
    val aprovadas = minhas.filter { it.situacao == SituacaoDisciplina.APROVADO || it.situacao == SituacaoDisciplina.DISPENSADO }
        .mapNotNull { nomeMatriz(it.nome, it.codigo) }.toSet()
    val cursando = minhas.filter { it.situacao == SituacaoDisciplina.CURSANDO && !it.arquivada }.mapNotNull { nomeMatriz(it.nome, it.codigo) }.toSet()
    return (aprovadas + marcadas) to cursando
}
