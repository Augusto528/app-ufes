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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
        columns = GridCells.Adaptive(290.dp),
        modifier = Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 28.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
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
            items(ordenarMaterias(p.ativas, ordem, crescente, p.resultados, p.avaliacoes, hoje), key = { it.id }) { d ->
                CardMateria(d, cores.getValue(d.id), p.resultados[d.id], p.frequencias[d.id], p.avaliacoes.filter { it.disciplinaId == d.id }, p.aulas.filter { it.disciplinaId == d.id }, hoje) { abrirDisciplina(d.id) }
            }
        }
    }
}
