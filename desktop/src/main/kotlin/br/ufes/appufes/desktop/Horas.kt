package br.ufes.appufes.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.AtividadeComplementar
import br.ufes.appufes.dominio.AtividadesComplementares
import br.ufes.appufes.ui.telas.TelaAtividades
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Aba Atividades no PC: a tela comum e a janela de registrar. O certificado é anexado no celular. */
@Composable
fun Horas(banco: BancoPc) {
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<AtividadeComplementar?>(null) }
    TelaAtividades(banco.extras()) { editando = it ?: AtividadeComplementar(descricao = "", horas = 0, data = LocalDate.now()) }
    editando?.let { a ->
        DialogoAtividade(a, { editando = null }, if (a.id == 0L) null else ({ escopo.launch { banco.extras().excluirAtividade(a) } })) { nova ->
            escopo.launch { if (nova.id == 0L) banco.extras().inserirAtividade(nova) else banco.extras().atualizarAtividade(nova) }
        }
    }
}

fun dataBr(d: LocalDate) = "%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year)

private fun lerData(t: String): LocalDate? = runCatching {
    val (d, m, a) = t.trim().split('/').map { it.toInt() }
    LocalDate.of(a, m, d)
}.getOrNull()

@Composable
private fun DialogoAtividade(a: AtividadeComplementar, fechar: () -> Unit, excluir: (() -> Unit)?, salvar: (AtividadeComplementar) -> Unit) {
    var descricao by remember { mutableStateOf(a.descricao) }
    var horas by remember { mutableStateOf(if (a.horas == 0) "" else a.horas.toString()) }
    var data by remember { mutableStateOf(a.data?.let(::dataBr) ?: "") }
    var tipo by remember { mutableStateOf(a.categoria) }
    val ok = descricao.isNotBlank() && horas.toIntOrNull()?.let { it > 0 } == true && (data.isBlank() || lerData(data) != null)
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (a.id == 0L) "Nova atividade" else "Editar atividade") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(horas, { horas = it.filter(Char::isDigit) }, label = { Text("Horas") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(data, { data = it }, label = { Text("Data (dd/mm/aaaa)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Tipo no PPC", style = MaterialTheme.typography.labelLarge)
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(AtividadesComplementares.tipos, key = { it.codigo }) { t ->
                        Row(Modifier.fillMaxWidth().clickable { tipo = t.codigo }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(tipo == t.codigo, { tipo = t.codigo })
                            Text("${t.nome} (${t.eixo.rotulo}, ${t.ch} h)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                salvar(a.copy(descricao = descricao.trim(), horas = horas.toInt(), data = lerData(data), categoria = tipo)); fechar()
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                excluir?.let { TextButton({ it(); fechar() }) { Text("Excluir") } }
                TextButton(fechar) { Text("Cancelar") }
            }
        },
    )
}
