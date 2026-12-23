package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.TituloTela
import br.ufes.appufes.ui.telas.fundoTela
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import br.ufes.appufes.ui.telas.ChipApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.TipoAvaliacao
import kotlinx.coroutines.launch
import br.ufes.appufes.ui.telas.CalendarioFaltas
import br.ufes.appufes.ui.telas.ResumoFaltas
import br.ufes.appufes.ui.telas.corDaMateria
import br.ufes.appufes.ui.telas.diasComFalta
import java.time.LocalDate
import java.math.BigDecimal
import java.time.LocalDateTime

/** "7,5" ou "7.5" → 7.5; vazio → null. */
fun lerNota(t: String): BigDecimal? = t.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toBigDecimalOrNull()

/** Detalhe da matéria: notas com o que falta para passar (MotorNotas, igual ao celular) e faltas. */
@Composable
fun TelaDisciplina(banco: BancoPc, id: Long, editar: () -> Unit, voltar: () -> Unit) {
    val d by remember(id) { banco.disciplinas().observar(id) }.collectAsState(initial = null)
    val avaliacoes by remember(id) { banco.avaliacoes().daDisciplina(id) }.collectAsState(initial = emptyList())
    val categorias by remember(id) { banco.categorias().daDisciplina(id) }.collectAsState(initial = emptyList())
    val extras by remember(id) { banco.categorias().extras(id) }.collectAsState(initial = emptyList())
    val aulas by remember(id) { banco.frequencia().aulas(id) }.collectAsState(initial = emptyList())
    val feriados by remember(banco) { banco.frequencia().feriados() }.collectAsState(initial = emptyList())
    val corMateria = corDaMateria(d, banco.disciplinas())
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<Avaliacao?>(null) }
    val m = d ?: return
    val r = MotorNotas.calcular(avaliacoes.map { it.item() }, m.regra, config = configNotas(m, categorias, extras))
    val f = MotorFrequencia.calcular(aulas.map { it.info() }, m.cargaHoraria, m.limiteFaltasEfetivo, LocalDateTime.now())

    LazyColumn(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(), contentPadding = PaddingValues(28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(voltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") }
                Column(Modifier.weight(1f)) {
                    Text(m.nome, style = MaterialTheme.typography.headlineMedium)
                    Text(listOf(m.codigo, "${m.creditos} créditos", m.professor, m.sala).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(editar) { Text("Editar matéria") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Numero(nota(r.mediaParcial), "média parcial", Modifier.weight(1f))
                Numero(nota(r.notaFinal ?: r.mediaSemestre), "média da matéria", Modifier.weight(1f))
                Numero(r.situacao.rotulo, "situação", Modifier.weight(1f))
            }
        }
        item {
            val texto = when {
                r.notaNecessariaNaFinal != null -> "Precisa de ${nota(r.notaNecessariaNaFinal)} na prova final."
                r.necessariaNasRestantes != null -> r.necessariaNasRestantes!!.let { n ->
                    if (n > BigDecimal.TEN) "Não dá para passar direto: vai para a final." else "Precisa de ${nota(n)} de média no que falta (${r.pendentes} pendentes)."
                }
                else -> null
            }
            texto?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Avaliações", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button({ editando = Avaliacao(disciplinaId = id, nome = "") }) { Text("Nova avaliação") }
            }
        }
        item { PainelCategorias(banco, m, categorias, avaliacoes) }
        items(avaliacoes, key = { it.id }) { a ->
            CardApp {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.nome, style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(a.tipo.rotulo, "peso ${nota(a.peso)}", a.data?.let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) }, a.status.rotulo).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${nota(a.nota)} / ${nota(a.notaMaxima)}", style = MaterialTheme.typography.titleLarge)
                    TextButton({ editando = a }) { Text("Editar") }
                }
                ExtrasDaAvaliacao(banco, a, extras, categorias, avaliacoes)
            }
        }
        item { PainelExtras(banco, m, extras, categorias, avaliacoes) }
        item { AnexosDaMateria(banco, id) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Faltas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
                CardApp {
                    ResumoFaltas(f, corMateria, diasComFalta(aulas).size)
                    Text("Marque as faltas na aba Faltas.", style = MaterialTheme.typography.bodySmall)
                }
                CalendarioFaltas(aulas, mapOf(m.id to m.nome), feriados, LocalDate.now(), largo = true)
            }
        }
    }

    editando?.let { a ->
        DialogoAvaliacao(a, fechar = { editando = null },
            excluir = if (a.id == 0L) null else ({ escopo.launch { banco.avaliacoes().excluir(a) }; editando = null }),
        ) { nova -> escopo.launch { if (nova.id == 0L) banco.avaliacoes().inserir(nova) else banco.avaliacoes().atualizar(nova) }; editando = null }
    }
}

@Composable
private fun Numero(valor: String, rotulo: String, modifier: Modifier) {
    CardApp(modifier) {
        Column {
            Text(valor, style = MaterialTheme.typography.headlineSmall)
            Text(rotulo, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DialogoAvaliacao(a: Avaliacao, fechar: () -> Unit, excluir: (() -> Unit)?, salvar: (Avaliacao) -> Unit) {
    var nome by remember { mutableStateOf(a.nome) }
    var tipo by remember { mutableStateOf(a.tipo) }
    var peso by remember { mutableStateOf(nota(a.peso)) }
    var max by remember { mutableStateOf(nota(a.notaMaxima)) }
    var valor by remember { mutableStateOf(a.nota?.let(::nota) ?: "") }
    val ok = nome.isNotBlank() && lerNota(peso) != null && lerNota(max) != null && (valor.isBlank() || lerNota(valor) != null)
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (a.id == 0L) "Nova avaliação" else "Editar avaliação") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.width(420.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TipoAvaliacao.PROVA, TipoAvaliacao.TRABALHO, TipoAvaliacao.LISTA, TipoAvaliacao.OUTRA).forEach { t ->
                        ChipApp(tipo == t, { tipo = t }, { Text(t.rotulo) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(peso, { peso = it }, label = { Text("Peso") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(max, { max = it }, label = { Text("Nota máxima") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(valor, { valor = it }, label = { Text("Nota (vazio = sem nota)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                val n = lerNota(valor)
                salvar(a.copy(nome = nome.trim(), tipo = tipo, peso = lerNota(peso)!!, notaMaxima = lerNota(max)!!, nota = n,
                    status = if (n != null) StatusAvaliacao.CORRIGIDA else if (a.status == StatusAvaliacao.CORRIGIDA) StatusAvaliacao.PENDENTE else a.status))
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                excluir?.let { TextButton(it) { Icon(Icons.Outlined.Delete, null); Text("Excluir") } }
                TextButton(fechar) { Text("Cancelar") }
            }
        },
    )
}
