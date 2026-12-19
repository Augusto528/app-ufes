package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.ui.telas.BarraProgresso
import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.Etiqueta
import br.ufes.appufes.ui.telas.TituloTela
import br.ufes.appufes.ui.telas.corDaLinha
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.theme.Etiquetas

/** Aba Curso: matriz com a situação de cada matéria e, numa aba interna, as horas complementares. */
@Composable
fun Curso(banco: BancoPc) {
    var parte by remember { mutableStateOf(0) }
    Column2(parte, { parte = it }) { when (parte) { 1 -> Horas(banco); 2 -> TelaDesempenho(banco); else -> Matriz(banco) } }
}

@Composable
private fun Column2(parte: Int, mudar: (Int) -> Unit, conteudo: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 28.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(parte == 0, { mudar(0) }, { Text("Matriz") })
            FilterChip(parte == 1, { mudar(1) }, { Text("Horas complementares") })
            FilterChip(parte == 2, { mudar(2) }, { Text("Desempenho") })
        }
        conteudo()
    }
}

@Composable
private fun Matriz(banco: BancoPc) {
    val c = CatalogoCurso.atual
    var optativas by remember { mutableStateOf(false) }
    val lista = c.itens.filter { it.optativa == optativas }.sortedWith(compareBy({ it.periodo ?: 99 }, { it.nome }))
    val (concluidas, cursando) = situacaoAtual(banco)
    val p = CatalogoCurso.progresso(concluidas, cursando)
    LazyColumn(
        Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(),
        contentPadding = PaddingValues(28.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TituloTela(c.curso, "${c.campus} · PPC ${c.ppc}")
            CardApp(Modifier.padding(top = 8.dp)) {
                Text("${p.obrigatoriasFeitas} de ${p.obrigatoriasTotal} obrigatórias · ${p.creditosOptativosFeitos} créditos de optativas",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                BarraProgresso(if (p.obrigatoriasTotal == 0) 0f else p.obrigatoriasFeitas.toFloat() / p.obrigatoriasTotal, MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!optativas, { optativas = false }, { Text("Obrigatórias") })
                FilterChip(optativas, { optativas = true }, { Text("Optativas") })
            }
        }
        items(lista, key = { it.nome }) { d ->
            CardApp {
                val (acesso, faltam) = CatalogoCurso.acesso(d, concluidas, cursando)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    when {
                        d.nome in concluidas -> Etiqueta("Cursada", Etiquetas.verde)
                        d.nome in cursando -> Etiqueta("Cursando", Etiquetas.amarelo)
                        acesso == CatalogoCurso.Acesso.PODE -> Etiqueta("Pode fazer", Etiquetas.verde)
                        acesso == CatalogoCurso.Acesso.APOS_SEMESTRE -> Etiqueta("Próximo período", Etiquetas.azul)
                        else -> Etiqueta("Travada", Etiquetas.vermelho)
                    }
                }
                if (faltam.isNotEmpty() && d.nome !in concluidas) Text("Falta: " + faltam.joinToString(", "), color = Etiquetas.vermelho, style = MaterialTheme.typography.bodySmall)
                Text(listOfNotNull(d.periodo?.let { "${it}º período" }, d.codigo, "${d.creditos} créditos", "${d.cargaHoraria} h").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (d.preRequisitos.isNotEmpty()) Text("Pré-requisitos: " + d.preRequisitos.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                if (d.siglasLinhas.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { d.siglasLinhas.forEach { Etiqueta(c.linhas[it] ?: it, corDaLinha(it)) } }
            }
        }
    }
}

/** Desempenho, meta de CR e exportação (as três seções do fim da aba Curso do celular). */
@Composable
private fun TelaDesempenho(banco: BancoPc) {
    LazyColumn(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(),
        contentPadding = PaddingValues(28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TituloTela("Desempenho", "CR por semestre, meta e exportação") }
        item { PainelDesempenho(banco) }
        item { PainelMetaCr(banco, 0) }
        item { PainelExportar(banco) }
    }
}
