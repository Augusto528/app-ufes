package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.ui.Ajustes
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.ImportadorPlano
import br.ufes.appufes.data.RespostaIa
import br.ufes.appufes.dominio.PromptPlano
import br.ufes.appufes.dominio.LeitorPlano
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode

/** As duas formas de importar o plano: leitura automática no app, ou prompt para colar numa IA de chat. */
class AcoesPlano(val lerPdf: () -> Unit, val comIa: () -> Unit)

/** Escolhe o PDF, mostra o que foi entendido (prévia) e só então cria as avaliações e guarda o plano. */
@Composable
fun importadorDePlano(banco: BancoApp, d: Disciplina): AcoesPlano {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val area = LocalClipboardManager.current
    var lendo by remember { mutableStateOf(false) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    var lido by remember { mutableStateOf<LeitorPlano.Resultado?>(null) }
    var modoIa by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf<String?>(null) }
    var resposta by remember { mutableStateOf("") }
    var erroResposta by remember { mutableStateOf<String?>(null) }
    var copiado by remember { mutableStateOf(false) }

    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lendo = true
            escopo.launch {
                val r = runCatching { withContext(Dispatchers.IO) { ImportadorPlano.lerTexto(ctx, uri) } }
                lendo = false
                r.onSuccess { texto ->
                    if (modoIa) { prompt = PromptPlano.montar(texto); resposta = ""; erroResposta = null; copiado = false }
                    else lido = LeitorPlano.ler(texto)
                }.onFailure { mensagem = it.message ?: "Não consegui ler este PDF." }
            }
        }
    }

    prompt?.let { p ->
        AlertDialog(
            onDismissRequest = { prompt = null },
            title = { Text("Importar com IA") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(dp())) {
                    val ia = Ajustes.ia
                    Text("1. Toque em \"Abrir no ${ia.rotulo}\": o prompt é copiado. Lá, cole (segure o campo de texto → Colar) e envie.")
                    Button(onClick = { area.setText(AnnotatedString(p)); copiado = true; abrirIa(ctx, ia) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir no ${ia.rotulo}")
                    }
                    TextButton(onClick = { area.setText(AnnotatedString(p)); copiado = true }) { Text(if (copiado) "Prompt copiado ✓" else "Só copiar o prompt") }
                    Text("2. Copie a resposta inteira da IA e cole aqui:")
                    OutlinedTextField(
                        resposta, { resposta = it; erroResposta = null }, modifier = Modifier.fillMaxWidth(),
                        minLines = 4, maxLines = 8, placeholder = { Text("{ ... }") }, isError = erroResposta != null,
                    )
                    TextButton(onClick = { area.getText()?.text?.let { resposta = it; erroResposta = null } }) { Text("Colar") }
                    erroResposta?.let { Text(it, color = Etiquetas.vermelho) }
                    Text("Você confere tudo na prévia antes de salvar. O app não envia nada para a internet.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(enabled = resposta.isNotBlank(), onClick = {
                    runCatching { RespostaIa.ler(resposta) }
                        .onSuccess { prompt = null; lido = it }
                        .onFailure { erroResposta = it.message ?: "Não entendi a resposta." }
                }) { Text("Ler resposta") }
            },
            dismissButton = { TextButton(onClick = { prompt = null }) { Text("Fechar") } },
        )
    }

    if (lendo) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Lendo o plano…") }, text = { CircularProgressIndicator() })
    mensagem?.let { m ->
        AlertDialog(onDismissRequest = { mensagem = null }, title = { Text("Plano de ensino") }, text = { Text(m) },
            confirmButton = { TextButton(onClick = { mensagem = null }) { Text("OK") } })
    }
    lido?.let { r ->
        val total = r.avaliacoes.fold(BigDecimal.ZERO) { s, a -> s + a.peso }
        AlertDialog(
            onDismissRequest = { lido = null },
            title = { Text("Plano de ensino") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(dp())) {
                    r.disciplina?.let { Text(it + (r.codigo?.let { c -> " · $c" } ?: ""), fontWeight = FontWeight.SemiBold) }
                    if (r.codigo != null && d.codigo.isNotBlank() && r.codigo != d.codigo) {
                        Text("Atenção: o código do plano (${r.codigo}) é diferente do desta matéria (${d.codigo}).", color = Etiquetas.vermelho)
                    }
                    val e = r.extras
                    val outros = listOfNotNull(
                        e.professor?.let { "professor" }, e.turma?.let { "turma" }, e.preRequisitos.takeIf { it.isNotEmpty() }?.let { "pré-requisitos" },
                        e.topicos.takeIf { it.isNotEmpty() }?.let { "conteúdo (${it.size} tópicos)" },
                        e.assuntos.takeIf { it.isNotEmpty() }?.let { "assunto das provas" }, e.formulaFinal?.let { "fórmula da final" },
                        e.pontosExtras?.let { "pontos extras" }, e.bibliografia?.let { "bibliografia" },
                    )
                    if (r.avaliacoes.isEmpty()) {
                        Text("Não consegui entender os pesos deste plano. Tente \"Importar plano com IA\" no menu ⋮ ou cadastre à mão.")
                        if (r.trecho.isNotBlank()) Text("Trecho sobre avaliação: " + r.trecho.take(1500), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Avaliações (${r.origem}):", style = MaterialTheme.typography.titleSmall)
                        r.avaliacoes.forEach { a ->
                            val pct = if (total.signum() == 0) BigDecimal.ZERO else a.peso.multiply(BigDecimal(100)).divide(total, 1, RoundingMode.HALF_UP)
                            Row(Modifier.fillMaxWidth()) {
                                Text("${a.nome} · ${a.tipo.rotulo}" + (r.datas[a.nome]?.let { " · " + it.format(DATA_LONGA) } ?: ""), modifier = Modifier.weight(1f))
                                Text("${pct.stripTrailingZeros().toPlainString().replace('.', ',')}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(
                            r.mediaAprovacao?.let { "Média para passar direto, pelo plano: ${formatarNota(it)}" } ?: "Média para passar direto: ${formatarNota(d.mediaAprovacao)} (padrão)",
                        )
                        Text("Avaliações com o mesmo nome que já existem não são duplicadas. " + if (r.datas.isEmpty()) "O plano não traz datas: coloque depois." else "Datas tiradas do cronograma do plano: confira.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (outros.isNotEmpty()) Text("Também guardo: " + outros.joinToString(", ") + ".", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                if (r.avaliacoes.isNotEmpty() || r.extras != LeitorPlano.Extras()) TextButton(onClick = {
                    lido = null
                    escopo.launch {
                        runCatching { ImportadorPlano.aplicar(banco, d.id, r) }
                            .onSuccess { mensagem = if (r.avaliacoes.isEmpty()) "Informações do plano guardadas na aba Outros." else "$it avaliação(ões) criada(s) com os pesos do plano." }
                            .onFailure { mensagem = it.message }
                    }
                }) { Text(if (r.avaliacoes.isEmpty()) "Guardar" else "Criar avaliações") }
            },
            dismissButton = { TextButton(onClick = { lido = null }) { Text("Fechar") } },
        )
    }
    val tipos = arrayOf("application/pdf", "application/octet-stream", "*/*")
    return AcoesPlano(lerPdf = { modoIa = false; escolher.launch(tipos) }, comIa = { modoIa = true; escolher.launch(tipos) })
}

private fun dp() = androidx.compose.ui.unit.Dp(8f)

/** Abre o app da IA, ou o site no navegador se o app não estiver instalado. O UFES em si não acessa a internet. */
internal fun abrirIa(ctx: Context, ia: Ajustes.Ia) {
    val intent = ctx.packageManager.getLaunchIntentForPackage(ia.pacote) ?: Intent(Intent.ACTION_VIEW, Uri.parse(ia.site))
    runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
