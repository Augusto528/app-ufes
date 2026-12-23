package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import br.ufes.appufes.dominio.Desempenho
import br.ufes.appufes.dominio.EventosAgenda
import br.ufes.appufes.dominio.Ics
import br.ufes.appufes.ui.telas.BotaoNeutro
import java.awt.FileDialog
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Exporta o boletim em PDF e as avaliações com data em .ics, no lugar que você escolher. */
@Composable
fun PainelExportar(banco: BancoPc) {
    val escopo = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoNeutro(onClick = { escopo.salvarComo("boletim-${LocalDate.now()}.pdf", "boletim", { aviso = it }) { BoletimPc.gravar(banco, it) } }) { Text("Boletim (PDF)") }
            BotaoNeutro(onClick = {
                escopo.salvarComo("avaliacoes.ics", "calendário", { aviso = it }) { f ->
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

/** Pergunta onde salvar e grava; [aviso] recebe o que aconteceu. */
private fun CoroutineScope.salvarComo(sugestao: String, o: String, aviso: (String) -> Unit, gravar: suspend (File) -> Unit) = launch {
    val d = withContext(Dispatchers.IO) { FileDialog(null as java.awt.Frame?, "Salvar $o", FileDialog.SAVE).apply { file = sugestao; isVisible = true } }
    val nome = d.file ?: return@launch
    aviso(if (runCatching { withContext(Dispatchers.IO) { gravar(File(d.directory, nome)) } }.isSuccess) "$o salvo" else "Não deu para salvar o $o")
}

/** Botão de baixar o boletim, usado em Desempenho. */
@Composable
fun BotaoBoletim(banco: BancoPc) {
    val escopo = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    Button({ escopo.salvarComo("boletim-${LocalDate.now()}.pdf", "boletim", { aviso = it }) { BoletimPc.gravar(banco, it) } }) { Text("Boletim (PDF)") }
    aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
}
