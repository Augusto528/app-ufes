package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorHorario
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.LeitorHorario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Devolve a ação "Importar horário (PDF)": escolhe o arquivo, lê, mostra a prévia, cadastra tudo e avisa como terminou.
 * [concluido] roda depois que as matérias entraram.
 */
@Composable
fun importadorDeHorario(banco: BancoApp, concluido: () -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var andamento by remember { mutableStateOf<String?>(null) }
    var resultado by remember { mutableStateOf<ResultadoImportacao?>(null) }
    var lido by remember { mutableStateOf<LeitorHorario.Resultado?>(null) }

    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            andamento = "Lendo o horário…"
            escopo.launch {
                val r = runCatching { withContext(Dispatchers.IO) { ImportadorHorario.lerPdf(ctx, uri) } }
                andamento = null
                r.onSuccess { if (it.materias.isEmpty()) resultado = ResultadoImportacao(false, "Não achei nenhuma matéria na grade deste PDF. Ele é o Horário Individual do Portal do Aluno?") else lido = it }
                    .onFailure { resultado = ResultadoImportacao.falha(it, "Não consegui ler este PDF.") }
            }
        }
    }

    andamento?.let { ImportacaoEmAndamento(it) }
    resultado?.let { r -> AvisoImportacao(r) { resultado = null } }
    lido?.let { r -> DialogoPrevia(r, fechar = { lido = null }) { nome, ini, fim ->
        lido = null
        andamento = "Importando o horário…"
        escopo.launch {
            resultado = runCatching {
                val feito = ImportadorHorario.importar(banco, r, nome, ini, fim)
                concluido()
                ResultadoImportacao(true, "Semestre $nome: ${feito.novasMaterias} matérias e ${feito.novosHorarios} horários cadastrados. " +
                    "Confira créditos e critérios de cada matéria e cadastre os feriados na aba Faltas.")
            }.getOrElse { ResultadoImportacao.falha(it, "Não consegui gravar o horário.") }
            andamento = null
        }
    } }

    return { escolher.launch(arrayOf("application/pdf")) }
}

@Composable
private fun DialogoPrevia(r: LeitorHorario.Resultado, fechar: () -> Unit, importar: (String, java.time.LocalDate, java.time.LocalDate) -> Unit) {
    var nome by remember { mutableStateOf(r.semestre ?: "") }
    val sugestao = CalendarioUfes.periodo(r.semestre)
    var ini by remember { mutableStateOf(sugestao?.first?.format(DATA_LONGA) ?: "") }
    var fim by remember { mutableStateOf(sugestao?.second?.format(DATA_LONGA) ?: "") }
    val dIni = lerData(ini)
    val dFim = lerData(fim)
    val ok = nome.isNotBlank() && dIni != null && dFim != null && !dFim.isBefore(dIni)

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Importar horário") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Semestre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(ini, { ini = it }, label = { Text("Início") }, isError = dIni == null, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(fim, { fim = it }, label = { Text("Fim") }, isError = dFim == null || (dIni != null && dFim.isBefore(dIni)), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(
                    if (sugestao != null) "Datas do calendário acadêmico da PROGRAD. Cadastre os feriados na aba Faltas."
                    else "Informe as datas do semestre letivo (dd/mm/aaaa) para o app gerar as aulas.",
                    style = MaterialTheme.typography.bodySmall,
                )
                r.materias.forEach { m ->
                    val limite = m.cargaHoraria / 4
                    Column {
                        Text(m.nome, fontWeight = FontWeight.SemiBold)
                        Text(
                            m.blocos.joinToString(" · ") { "${nomeDia(it.dia).take(3)} ${hora(it.inicio)}–${hora(it.fim)}" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "${m.horasSemanais} h/semana · ${m.cargaHoraria} h no semestre · presença mínima ${m.cargaHoraria - limite} h (até $limite h de falta)" +
                                (m.catalogo?.let { " · ${it.creditos} cr" + if (it.optativa) " · optativa" else "" } ?: " · fora da matriz: confira créditos"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { importar(nome.trim(), dIni!!, dFim!!) }) { Text("Importar") } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}
