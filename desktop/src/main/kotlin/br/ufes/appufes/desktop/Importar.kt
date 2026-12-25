package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import br.ufes.appufes.ui.telas.AvisoImportacao
import br.ufes.appufes.ui.telas.BotaoNeutro
import br.ufes.appufes.ui.telas.ImportacaoEmAndamento
import br.ufes.appufes.ui.telas.ResultadoImportacao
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

internal fun escolherArquivo(janela: Frame, titulo: String, extensao: String): File? {
    val d = FileDialog(janela, titulo, FileDialog.LOAD).apply { setFilenameFilter { _, nome -> nome.endsWith(extensao, true) }; isVisible = true }
    return d.file?.let { File(d.directory, it) }
}

/** Troca os dados do PC pelo backup e conta o que entrou, ou explica por que não deu (nesse caso os dados atuais ficam). */
internal suspend fun importarBackup(importar: suspend () -> BancoPc, trocarBanco: (BancoPc) -> Unit): ResultadoImportacao = try {
    val novo = withContext(Dispatchers.IO) { importar() }
    trocarBanco(novo)
    val semestres = novo.semestres().todos().first().size
    val materias = novo.disciplinas().todas().size
    ResultadoImportacao(true, "Os dados do backup já estão no PC. Semestres: $semestres. Matérias: $materias.")
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    ResultadoImportacao(false, "Este arquivo não é um backup do app UFES ou veio de uma versão que este PC não abre. Os dados do PC continuam como estavam.\n\nDetalhe: ${e.message ?: e.javaClass.simpleName}")
}

/** Importar: backup do celular, histórico acadêmico (PDF) ou oferta do colegiado (PDF). Termina sempre num pop-up com o resultado. */
@Composable
fun Importar(janela: Frame, banco: BancoPc, fechar: () -> Unit, trocarBanco: (BancoPc) -> Unit) {
    val escopo = rememberCoroutineScope()
    var andamento by remember { mutableStateOf<String?>(null) }
    var resultado by remember { mutableStateOf<ResultadoImportacao?>(null) }
    var previa by remember { mutableStateOf<Pair<LeitorHistorico.Resultado, List<PlanoHistorico.Mudanca>>?>(null) }

    // [bloco] devolve o resultado para o pop-up, ou null quando ainda falta confirmar a prévia.
    fun rodar(titulo: String, bloco: suspend () -> ResultadoImportacao?) {
        andamento = titulo
        escopo.launch {
            resultado = runCatching { bloco() }.getOrElse { ResultadoImportacao.falha(it) }
            andamento = null
        }
    }

    val p = previa
    val fim = resultado
    val titulo = andamento
    when {
        titulo != null -> ImportacaoEmAndamento(titulo)
        fim != null -> AvisoImportacao(fim, fechar)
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
                        if (novas + atualiza == 0) Text("Tudo já está igual ao histórico: não há nada para importar.")
                        else Text("$novas matérias novas, $atualiza atualizadas, ${mudancas.size - novas - atualiza} já iguais.")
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
                    TextButton(enabled = novas + atualiza > 0, onClick = {
                        previa = null
                        rodar("Importando o histórico…") { ResultadoImportacao(true, "Histórico importado: ${banco.aplicarHistorico(mudancas)} matérias atualizadas ou criadas.") }
                    }) { Text("Importar") }
                },
                dismissButton = { TextButton(fechar) { Text("Cancelar") } },
            )
        }
        else -> AlertDialog(
            onDismissRequest = fechar,
            title = { Text("Importar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoNeutro({
                        val f = escolherArquivo(janela, "Backup do celular (Ajustes › Backup › Salvar)", "") ?: return@BotaoNeutro
                        rodar("Importando o backup…") { importarBackup({ Dados.importar(banco, f) }, trocarBanco) }
                    }) { Text("Backup do celular (substitui os dados do PC)") }
                    BotaoNeutro({
                        val f = escolherArquivo(janela, "Histórico Acadêmico (PDF do portal)", ".pdf") ?: return@BotaoNeutro
                        rodar("Lendo o histórico…") {
                            val lido = withContext(Dispatchers.IO) { Pdf.historico(f).let { it to PlanoHistorico.planejar(banco.semestres(), banco.disciplinas(), it) } }
                            if (lido.first.linhas.isEmpty()) ResultadoImportacao(false, "Não achei nenhuma matéria neste PDF. Ele é o Histórico Acadêmico do Portal do Aluno?")
                            else { previa = lido; null }
                        }
                    }) { Text("Histórico acadêmico (PDF)") }
                    BotaoNeutro({
                        val f = escolherArquivo(janela, "Oferta de Disciplinas por Curso (PDF)", ".pdf") ?: return@BotaoNeutro
                        rodar("Lendo a oferta…") {
                            val o = withContext(Dispatchers.IO) { Pdf.oferta(f) }
                            Oferta.salvar(banco.ofertas(), o, banco.ofertas().ultima().first())
                            ResultadoImportacao(true, "Oferta importada: ${o.disciplinas.size} disciplinas. Veja em Planejar.")
                        }
                    }) { Text("Oferta do colegiado (PDF)") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(fechar) { Text("Fechar") } },
        )
    }
}
