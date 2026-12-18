package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorHistorico
import br.ufes.appufes.data.PlanoHistorico.Acao
import br.ufes.appufes.dominio.LeitorHistorico
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Devolve a ação "Importar histórico (PDF)": lê, mostra o que muda e só grava depois de confirmar. */
@Composable
fun importadorDeHistorico(banco: BancoApp, concluido: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var lendo by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var previa by remember { mutableStateOf<Pair<LeitorHistorico.Resultado, List<br.ufes.appufes.data.PlanoHistorico.Mudanca>>?>(null) }

    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lendo = true
            escopo.launch {
                val r = runCatching {
                    withContext(Dispatchers.IO) { ImportadorHistorico.lerPdf(ctx, uri).let { it to ImportadorHistorico.planejar(banco, it) } }
                }
                lendo = false
                r.onSuccess { if (it.first.linhas.isEmpty()) erro = "Não achei nenhuma matéria neste PDF. Ele é o Histórico Acadêmico do Portal do Aluno?" else previa = it }
                    .onFailure { erro = it.message ?: "Não consegui ler este PDF." }
            }
        }
    }

    if (lendo) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Lendo o PDF…") }, text = { CircularProgressIndicator() })
    erro?.let { msg ->
        AlertDialog(
            onDismissRequest = { erro = null }, title = { Text("Importar histórico") }, text = { Text(msg) },
            confirmButton = { TextButton(onClick = { erro = null }) { Text("OK") } },
        )
    }
    previa?.let { (r, mudancas) ->
        val muda = mudancas.filter { it.acao != Acao.IGUAL }
        val ignoradas = r.linhas.filter { ImportadorHistorico.situacao(it.situacao) == null }
        AlertDialog(
            onDismissRequest = { previa = null },
            title = { Text("Histórico: ${r.linhas.size} matérias") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    r.crOficial?.let { Text("CR no histórico: ${it.toPlainString().replace('.', ',')}", fontWeight = FontWeight.Bold) }
                    if (muda.isEmpty()) Text("Tudo já está igual ao histórico.")
                    for (m in muda) {
                        val nota = m.novaNota?.let(::formatarNota) ?: "sem nota"
                        val antes = m.existente?.notaFinal?.let(::formatarNota)
                        Text(
                            "${m.linha.semestre} · ${m.nome}: " + when {
                                m.acao == Acao.NOVA -> "nova, $nota (${m.linha.situacao})"
                                antes != null && antes != nota -> "$antes → $nota"
                                else -> "$nota, código/créditos/CH oficiais"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val iguais = mudancas.size - muda.size
                    if (iguais > 0) Text("$iguais sem mudança.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ignoradas.isNotEmpty()) Text(
                        "Não importadas: " + ignoradas.joinToString { "${it.nome} (${LeitorHistorico.SITUACOES[it.situacao]})" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("Só mudam nota, situação, código, créditos, CH e semestre. Avaliações, faltas e anotações ficam.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(enabled = muda.isNotEmpty(), onClick = {
                    escopo.launch {
                        runCatching { ImportadorHistorico.aplicar(banco, mudancas) }
                            .onSuccess { previa = null; concluido("Histórico importado: $it matérias atualizadas ou criadas.") }
                            .onFailure { erro = it.message }
                    }
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { previa = null }) { Text("Cancelar") } },
        )
    }
    return { escolher.launch(arrayOf("application/pdf")) }
}
