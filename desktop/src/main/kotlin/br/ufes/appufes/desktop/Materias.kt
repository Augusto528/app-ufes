package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.telas.BotaoIcone
import br.ufes.appufes.ui.telas.BotaoTopo
import br.ufes.appufes.ui.telas.CardMateria
import br.ufes.appufes.ui.telas.EstadoVazio
import br.ufes.appufes.ui.telas.Icones
import br.ufes.appufes.ui.telas.OrdemMaterias
import br.ufes.appufes.ui.telas.SeletorOrdem
import br.ufes.appufes.ui.telas.aulasDeHojeSemFalta
import br.ufes.appufes.ui.telas.coresDasMaterias
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.telas.marcarFalta
import br.ufes.appufes.ui.telas.ordenarMaterias
import br.ufes.appufes.ui.telas.saudacao
import kotlinx.coroutines.launch
import java.util.prefs.Preferences

/** Tela inicial: os mesmos cards do celular. Os números e o sininho ficam na lateral. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Materias(banco: BancoPc, p: PainelPc, novoSemestre: () -> Unit, abrirDisciplina: (Long) -> Unit, editar: (id: Long, semestre: Long) -> Unit, abrir: (String) -> Unit) {
    val prefs = remember { Preferences.userRoot().node("br/ufes/appufes") }
    var ordem by remember { mutableStateOf(OrdemMaterias.de(prefs.get("ordem_materias", null))) }
    var crescente by remember { mutableStateOf(prefs.getBoolean("nota_crescente", false)) }
    val escopo = rememberCoroutineScope()
    val sem = p.semestre
    val hoje = p.agora.toLocalDate()
    val ids = p.ativas.map { it.id }.toSet()
    val cores = coresDasMaterias(ids)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(LARGURA_CARD),
        modifier = Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 28.dp), horizontalArrangement = Arrangement.spacedBy(ESPACO), verticalArrangement = Arrangement.spacedBy(ESPACO),
    ) {
        if (sem == null) item(span = { GridItemSpan(maxLineSpan) }) {
            EstadoVazio(Icons.Outlined.MenuBook, "Nenhum dado ainda. Importe o backup do celular (Ajustes › Importar) ou crie um semestre.") {
                Button(novoSemestre) { Text("Criar semestre") }
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.Bottom) {
                    Column {
                        Text("${saudacao(p.agora.hour)} · ${sem.nome}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (p.ativas.size == 1) "Sua 1 matéria" else "Suas ${p.ativas.size} matérias", style = MaterialTheme.typography.headlineLarge)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        BotaoIcone(Icons.Outlined.Search, "Buscar", 42) { abrir("busca") }
                        BotaoIcone(Icones.Desempenho, "Resumo do semestre", 42) { abrir("resumo") }
                        BotaoTopo("Lançar notas") { abrir("lancar") }
                        val semFalta = aulasDeHojeSemFalta(p.aulas, ids, hoje)
                        if (semFalta.isNotEmpty()) BotaoTopo("Faltei hoje") { escopo.launch { semFalta.forEach { banco.frequencia().atualizarAula(marcarFalta(it, true)) } } }
                        BotaoTopo("Matéria", principal = true, icone = Icons.Filled.Add) { editar(0, sem.id) }
                    }
                }
            }
            if (p.ativas.size > 1) item(span = { GridItemSpan(maxLineSpan) }) {
                SeletorOrdem(ordem, crescente) { o, c -> ordem = o; crescente = c; prefs.put("ordem_materias", o.name); prefs.putBoolean("nota_crescente", c) }
            }
            if (p.ativas.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                EstadoVazio(Icons.Outlined.MenuBook, "Nenhuma matéria neste semestre.") { Button({ editar(0, sem.id) }) { Text("Cadastrar matéria") } }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                GradeIgual(LARGURA_CARD, ESPACO) {
                    ordenarMaterias(p.ativas, ordem, crescente, p.resultados, p.avaliacoes, hoje).forEach { d ->
                        key(d.id) {
                            CardMateria(d, cores.getValue(d.id), p.resultados[d.id], p.frequencias[d.id], p.avaliacoes.filter { it.disciplinaId == d.id }, p.aulas.filter { it.disciplinaId == d.id }, hoje, esticar = true) { abrirDisciplina(d.id) }
                        }
                    }
                }
            }
        }
    }
}

private val LARGURA_CARD = 290.dp
private val ESPACO = 14.dp

/** Quantas colunas couberem, com todos os itens da altura do mais alto (a grade do Compose deixa cada um com a sua). */
@Composable
internal fun GradeIgual(larguraMinima: Dp, espaco: Dp, conteudo: @Composable () -> Unit) = Layout(conteudo, Modifier.fillMaxWidth()) { itens, limites ->
    val vao = espaco.roundToPx()
    val colunas = ((limites.maxWidth + vao) / (larguraMinima.roundToPx() + vao)).coerceAtLeast(1)
    val largura = (limites.maxWidth - vao * (colunas - 1)) / colunas
    val altura = itens.maxOfOrNull { it.maxIntrinsicHeight(largura) } ?: 0
    val linhas = (itens.size + colunas - 1) / colunas
    val medidos = itens.map { it.measure(Constraints.fixed(largura, altura)) }
    layout(limites.maxWidth, (linhas * (altura + vao) - vao).coerceAtLeast(0)) {
        medidos.forEachIndexed { i, m -> m.placeRelative(i % colunas * (largura + vao), i / colunas * (altura + vao)) }
    }
}
