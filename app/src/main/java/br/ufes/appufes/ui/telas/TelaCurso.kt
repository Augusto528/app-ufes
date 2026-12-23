package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.AtividadeComplementar
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.dominio.AtividadesComplementares
import br.ufes.appufes.ui.Anexos
import kotlinx.coroutines.launch

/** Aba Atividades no Android: a tela comum e a janela de registrar, com o certificado anexado. */
@Composable
fun AtividadesAndroid(banco: BancoApp) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val extras = banco.extras()
    var atividade by remember { mutableStateOf<AtividadeComplementar?>(null) }
    TelaAtividades(extras) { atividade = it ?: AtividadeComplementar(descricao = "", horas = 0) }

    atividade?.let { a ->
        var descricao by remember(a.id) { mutableStateOf(a.descricao) }
        var categoria by remember(a.id) { mutableStateOf(a.categoria) }
        var horas by remember(a.id) { mutableStateOf(if (a.horas > 0) a.horas.toString() else "") }
        var data by remember(a.id) { mutableStateOf(a.data?.format(DATA_LONGA) ?: "") }
        var arquivo by remember(a.id) { mutableStateOf(a.arquivo) }
        val anexar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runCatching { Anexos.copiar(ctx, uri) }.onSuccess { arquivo = it }
        }
        val h = horas.trim().toIntOrNull()?.takeIf { it > 0 }
        val dataOk = data.isBlank() || lerData(data) != null
        AlertDialog(
            onDismissRequest = { atividade = null },
            title = { Text(if (a.id == 0L) "Nova atividade" else "Atividade") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição") }, modifier = Modifier.fillMaxWidth())
                    var abrirTipos by remember { mutableStateOf(false) }
                    val tipoAtual = AtividadesComplementares.tipo(categoria)
                    Box {
                        BotaoNeutro(onClick = { abrirTipos = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tipoAtual?.let { "${it.eixo.rotulo} · ${it.nome}" } ?: "Escolher o tipo (tabela do PPC)", maxLines = 2)
                        }
                        DropdownMenu(abrirTipos, { abrirTipos = false }) {
                            AtividadesComplementares.tipos.forEach { t ->
                                DropdownMenuItem(text = { Text("${t.eixo.rotulo} · ${t.nome}") }, onClick = { categoria = t.codigo; abrirTipos = false })
                            }
                        }
                    }
                    tipoAtual?.let { Text("Na tabela do PPC: ${it.ch} h (${it.codigo}). Use as horas do seu certificado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    OutlinedTextField(horas, { horas = it }, label = { Text("Horas") }, isError = horas.isNotBlank() && h == null, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(data, { data = it }, label = { Text("Data (dd/mm/aaaa, opcional)") }, isError = !dataOk, modifier = Modifier.fillMaxWidth())
                    Row {
                        TextButton(onClick = { anexar.launch(arrayOf("application/pdf", "image/*")) }) { Text(if (arquivo.isBlank()) "Anexar certificado" else "Trocar certificado") }
                        if (arquivo.isNotBlank()) TextButton(onClick = { Anexos.abrir(ctx, arquivo) }) { Text("Abrir") }
                    }
                    if (a.id != 0L) TextButton(onClick = {
                        atividade = null
                        escopo.launch { extras.excluirAtividade(a); Anexos.apagar(ctx, a.arquivo) }
                    }) { Text("Excluir") }
                }
            },
            confirmButton = {
                TextButton(enabled = descricao.isNotBlank() && h != null && dataOk, onClick = {
                    atividade = null
                    val nova = a.copy(descricao = descricao.trim(), categoria = categoria.trim(), horas = h!!, data = lerData(data), arquivo = arquivo)
                    escopo.launch {
                        if (a.id == 0L) extras.inserirAtividade(nova) else extras.atualizarAtividade(nova)
                        if (a.arquivo.isNotBlank() && a.arquivo != arquivo) Anexos.apagar(ctx, a.arquivo)
                    }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { atividade = null }) { Text("Cancelar") } },
        )
    }
}
