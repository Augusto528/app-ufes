package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Switch
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.MetodoMedia
import br.ufes.appufes.ui.telas.*
import br.ufes.appufes.ui.telas.BotaoNeutro
import br.ufes.appufes.ui.telas.TelaComVoltar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaEditarDisciplina(banco: BancoPc, id: Long, semestreId: Long, voltar: () -> Unit, aposExcluir: () -> Unit = voltar) {
    val dao = banco.disciplinas()
    val escopo = rememberCoroutineScope()
    var original by remember { mutableStateOf<Disciplina?>(null) }
    var carregado by remember { mutableStateOf(id == 0L) }

    var nome by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var professor by remember { mutableStateOf("") }
    var creditos by remember { mutableStateOf("") }
    var cargaHoraria by remember { mutableStateOf("") }
    var aulasPorSemana by remember { mutableStateOf("") }
    var duracaoAula by remember { mutableStateOf("") }
    var sala by remember { mutableStateOf("") }
    var limiteFaltas by remember { mutableStateOf("") }
    var situacao by remember { mutableStateOf(SituacaoDisciplina.CURSANDO) }
    var notaFinal by remember { mutableStateOf("") }
    var optativa by remember { mutableStateOf(false) }
    var observacoes by remember { mutableStateOf("") }
    var metodo by remember { mutableStateOf(MetodoMedia.PONDERADA) }
    var mediaAprovacao by remember { mutableStateOf("7") }
    var temProvaFinal by remember { mutableStateOf(true) }
    var mediaMinimaFinal by remember { mutableStateOf("5") }
    var confirmarExclusao by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            dao.porId(id)?.let { d ->
                original = d
                nome = d.nome; codigo = d.codigo; professor = d.professor
                creditos = d.creditos.toString(); cargaHoraria = d.cargaHoraria.toString()
                aulasPorSemana = d.aulasPorSemana?.toString() ?: ""
                duracaoAula = d.duracaoAulaMin?.toString() ?: ""
                sala = d.sala; limiteFaltas = d.limiteFaltas?.toString() ?: ""
                situacao = d.situacao; notaFinal = d.notaFinal?.let(::formatarNota) ?: ""
                optativa = d.optativa; observacoes = d.observacoes
                metodo = d.metodoMedia; mediaAprovacao = formatarNota(d.mediaAprovacao)
                temProvaFinal = d.temProvaFinal; mediaMinimaFinal = formatarNota(d.mediaMinimaFinal)
            }
            carregado = true
        }
    }

    val nota = br.ufes.appufes.ui.telas.lerNota(notaFinal)
    val chNum = cargaHoraria.toIntOrNull() ?: 0
    fun inteiroValido(t: String) = t.isBlank() || (t.toIntOrNull()?.let { it >= 0 } == true)
    val camposInteiros = listOf(creditos, cargaHoraria, aulasPorSemana, duracaoAula, limiteFaltas)
    val aprovacaoLida = br.ufes.appufes.ui.telas.lerNota(mediaAprovacao).getOrNull()
    val minimaFinalLida = br.ufes.appufes.ui.telas.lerNota(mediaMinimaFinal).getOrNull()
    val valido = nome.isNotBlank() && camposInteiros.all(::inteiroValido) && nota.isSuccess &&
        aprovacaoLida != null && minimaFinalLida != null

    TelaComVoltar(if (id == 0L) "Nova matéria" else "Editar matéria", voltar) { pad ->
        if (!carregado) return@TelaComVoltar
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CardApp {
                Text("Identificação", style = MaterialTheme.typography.titleMedium)
                Campo("Nome *", nome, { nome = it })
                // Sugestões da matriz do curso: um toque preenche código, créditos, carga horária e se é optativa.
                val digitado = CatalogoCurso.chave(nome)
                if (digitado.length >= 3 && CatalogoCurso.buscar(codigo, nome) == null) {
                    CatalogoCurso.itens.filter { CatalogoCurso.chave(it.nome).contains(digitado) || it.codigo?.contains(nome.trim().uppercase()) == true }
                        .take(5).forEach { item ->
                            TextButton(onClick = {
                                nome = item.nome
                                item.codigo?.let { codigo = it }
                                creditos = item.creditos.toString()
                                cargaHoraria = item.cargaHoraria.toString()
                                optativa = item.optativa
                            }) {
                                Text(item.nome + " · " + (item.periodo?.let { "${it}º período" } ?: "optativa") + " · ${item.creditos} cr · ${item.cargaHoraria} h")
                            }
                        }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Campo("Código", codigo, { codigo = it.uppercase() }, Modifier.weight(1f))
                    Campo("Sala", sala, { sala = it }, Modifier.weight(1f))
                }
                Campo("Professor", professor, { professor = it })
                }
                CardApp {
                Text("Carga horária e faltas", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampoNumero("Créditos", creditos, { creditos = it }, Modifier.weight(1f))
                    CampoNumero("Carga horária (h)", cargaHoraria, { cargaHoraria = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampoNumero("Aulas por semana", aulasPorSemana, { aulasPorSemana = it }, Modifier.weight(1f))
                    CampoNumero("Duração da aula (min)", duracaoAula, { duracaoAula = it }, Modifier.weight(1f))
                }
                CampoNumero(
                    "Limite de faltas (horas-aula)",
                    limiteFaltas,
                    { limiteFaltas = it },
                    ajuda = "Vazio = 25% da carga horária (${chNum / 4} h), pela frequência mínima de 75% do Regimento da UFES",
                )
                }
                CardApp {
                Text("Situação e nota", style = MaterialTheme.typography.titleMedium)

                var menu by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = it }) {
                    OutlinedTextField(
                        value = situacao.rotulo,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Situação") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        SituacaoDisciplina.entries.forEach { s ->
                            DropdownMenuItem(text = { Text(s.rotulo) }, onClick = { situacao = s; menu = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = notaFinal,
                    onValueChange = { notaFinal = it },
                    label = { Text("Nota final lançada (histórico, sem avaliações)") },
                    isError = nota.isFailure,
                    supportingText = { nota.exceptionOrNull()?.let { Text(it.message ?: "Nota inválida") } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Optativa", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = optativa, onCheckedChange = { optativa = it })
                }
                }
                CardApp {
                Text("Critério de aprovação", style = MaterialTheme.typography.titleMedium)
                Escolha("Cálculo da média", metodo.rotulo, MetodoMedia.entries.map { it.rotulo }) { metodo = MetodoMedia.entries[it] }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampoDecimal("Média para aprovar", mediaAprovacao, { mediaAprovacao = it }, aprovacaoLida == null, Modifier.weight(1f))
                    CampoDecimal("Mínimo após a final", mediaMinimaFinal, { mediaMinimaFinal = it }, minimaFinalLida == null, Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tem prova final", style = MaterialTheme.typography.bodyLarge)
                        Text("Nota final = (média + final) / 2", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = temProvaFinal, onCheckedChange = { temProvaFinal = it })
                }
                Text(
                    "Padrão do Regimento Geral da UFES: média 7 aprova direto; abaixo disso, prova final e aprovação com 5. Ajuste se o plano de ensino disser outra coisa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                }
                CardApp {
                Text("Observações", style = MaterialTheme.typography.titleMedium)
                Campo("Anotações sobre a matéria", observacoes, { observacoes = it }, singleLine = false)
                }

                Button(
                    enabled = valido,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val d = (original ?: Disciplina(semestreId = semestreId, nome = "")).copy(
                            nome = nome.trim(),
                            codigo = codigo.trim(),
                            professor = professor.trim(),
                            creditos = creditos.toIntOrNull() ?: 0,
                            cargaHoraria = cargaHoraria.toIntOrNull() ?: 0,
                            aulasPorSemana = aulasPorSemana.toIntOrNull(),
                            duracaoAulaMin = duracaoAula.toIntOrNull(),
                            sala = sala.trim(),
                            limiteFaltas = limiteFaltas.toIntOrNull(),
                            situacao = situacao,
                            notaFinal = nota.getOrNull(),
                            optativa = optativa,
                            observacoes = observacoes.trim(),
                            metodoMedia = metodo,
                            mediaAprovacao = aprovacaoLida!!,
                            temProvaFinal = temProvaFinal,
                            mediaMinimaFinal = minimaFinalLida!!,
                        )
                        escopo.launch {
                            if (d.id == 0L) dao.inserir(d) else dao.atualizar(d)
                            voltar()
                        }
                    },
                ) { Text("Salvar", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }

                original?.let { d ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BotaoNeutro(
                            modifier = Modifier.weight(1f),
                            onClick = { escopo.launch { dao.definirArquivada(d.id, !d.arquivada); voltar() } },
                        ) { Text(if (d.arquivada) "Desarquivar" else "Arquivar") }
                        BotaoNeutro(modifier = Modifier.weight(1f), onClick = { confirmarExclusao = true }) { Text("Excluir") }
                    }
                }
            }
        }
    }

    if (confirmarExclusao) {
        AlertDialog(
            onDismissRequest = { confirmarExclusao = false },
            title = { Text("Excluir ${original?.nome}?") },
            text = { Text("A matéria e todos os dados dela serão apagados. Para só esconder, use Arquivar.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarExclusao = false
                    original?.let { escopo.launch { dao.excluir(it); aposExcluir() } }
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Campo(rotulo: String, valor: String, mudar: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), singleLine: Boolean = true) {
    OutlinedTextField(value = valor, onValueChange = mudar, label = { Text(rotulo) }, singleLine = singleLine, modifier = modifier)
}

@Composable
private fun CampoNumero(rotulo: String, valor: String, mudar: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), ajuda: String? = null) {
    OutlinedTextField(
        value = valor,
        onValueChange = { novo -> mudar(novo.filter(Char::isDigit)) },
        label = { Text(rotulo) },
        supportingText = ajuda?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier,
    )
}
