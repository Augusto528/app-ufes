package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Oferta
import br.ufes.appufes.data.PlanoHistorico
import br.ufes.appufes.data.PlanoHistorico.Acao
import br.ufes.appufes.dominio.LeitorHistorico
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

private fun escolherArquivo(janela: Frame, titulo: String, extensao: String): File? {
    val d = FileDialog(janela, titulo, FileDialog.LOAD).apply { setFilenameFilter { _, nome -> nome.endsWith(extensao, true) }; isVisible = true }
    return d.file?.let { File(d.directory, it) }
}

/** Importar: backup do celular, histórico acadêmico (PDF) ou oferta do colegiado (PDF). */
@Composable
fun Importar(janela: Frame, banco: BancoPc, fechar: () -> Unit, avisar: (String) -> Unit, trocarBanco: (BancoPc) -> Unit) {
    val escopo = rememberCoroutineScope()
    var lendo by remember { mutableStateOf(false) }
    var previa by remember { mutableStateOf<Pair<LeitorHistorico.Resultado, List<PlanoHistorico.Mudanca>>?>(null) }

    fun rodar(bloco: suspend () -> String?) {
        lendo = true
        escopo.launch {
            val msg = runCatching { bloco() }.getOrElse { it.message ?: "Não consegui ler o arquivo." }
            lendo = false
            msg?.let { avisar(it); fechar() }
        }
    }

    val p = previa
    when {
        lendo -> AlertDialog({}, confirmButton = {}, title = { Text("Lendo…") }, text = { CircularProgressIndicator() })
        p != null -> {
            val (r, mudancas) = p
            val novas = mudancas.count { it.acao == Acao.NOVA }
            val atualiza = mudancas.count { it.acao == Acao.ATUALIZA }
            val ignoradas = r.linhas.filter { PlanoHistorico.situacao(it.situacao) == null }
            AlertDialog(
                onDismissRequest = fechar,
                title = { Text("Importar histórico") },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("$novas matérias novas, $atualiza atualizadas, ${mudancas.size - novas - atualiza} já iguais.")
                        mudancas.filter { it.acao != Acao.IGUAL }.forEach { m ->
                            Text("${if (m.acao == Acao.NOVA) "Nova" else "Atualiza"}: ${m.nome} (${m.linha.semestre}) · ${m.novaSituacao?.rotulo ?: ""} ${nota(m.novaNota)}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        if (ignoradas.isNotEmpty()) Text("Não importadas: " + ignoradas.joinToString { "${it.nome} (${LeitorHistorico.SITUACOES[it.situacao]})" },
                            style = MaterialTheme.typography.bodySmall)
                        Text("Avaliações, faltas e anotações não mudam.", style = MaterialTheme.typography.labelSmall)
                    }
                },
                confirmButton = {
                    TextButton(enabled = novas + atualiza > 0, onClick = { previa = null; rodar { "${banco.aplicarHistorico(mudancas)} matérias importadas do histórico." } }) { Text("Importar") }
                },
                dismissButton = { TextButton(fechar) { Text("Cancelar") } },
            )
        }
        else -> AlertDialog(
            onDismissRequest = fechar,
            title = { Text("Importar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({
                        val f = escolherArquivo(janela, "Backup do celular (Ajustes › Backup › Salvar)", "") ?: return@OutlinedButton
                        rodar {
                            runCatching { Dados.importar(banco, f) }.fold(
                                { trocarBanco(it); "Dados do celular importados." },
                                { "Este arquivo não é um backup desta versão do app (${it.message})." },
                            )
                        }
                    }) { Text("Backup do celular (substitui os dados do PC)") }
                    OutlinedButton({
                        val f = escolherArquivo(janela, "Histórico Acadêmico (PDF do portal)", ".pdf") ?: return@OutlinedButton
                        lendo = true
                        escopo.launch {
                            runCatching { withContext(Dispatchers.IO) { Pdf.historico(f).let { it to PlanoHistorico.planejar(banco.semestres(), banco.disciplinas(), it) } } }
                                .onSuccess { previa = it }.onFailure { avisar(it.message ?: "Não consegui ler o histórico."); fechar() }
                            lendo = false
                        }
                    }) { Text("Histórico acadêmico (PDF)") }
                    OutlinedButton({
                        val f = escolherArquivo(janela, "Oferta de Disciplinas por Curso (PDF)", ".pdf") ?: return@OutlinedButton
                        rodar {
                            val o = withContext(Dispatchers.IO) { Pdf.oferta(f) }
                            Oferta.salvar(banco.ofertas(), o, banco.ofertas().ultima().first())
                            "Oferta ${o.semestre ?: ""} importada: veja em Matrícula."
                        }
                    }) { Text("Oferta do colegiado (PDF)") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(fechar) { Text("Fechar") } },
        )
    }
}
