package br.ufes.appufes.ui.telas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.ExtrasDao
import br.ufes.appufes.data.HistoricoDao
import br.ufes.appufes.data.PlanoMatricula
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.CatalogoCurso.Acesso
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.Planejador
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal
import kotlinx.coroutines.launch

/** Aba Simular, igual no celular e no PC: o plano da próxima matrícula e a meta de CR. */
@Composable
fun TelaSimular(disciplinas: DisciplinaDao, historico: HistoricoDao, extras: ExtrasDao, metaSalva: String, guardarMeta: (String) -> Unit) {
    val escopo = rememberCoroutineScope()
    val minhas by remember(disciplinas) { disciplinas.observarTodas() }.collectAsState(initial = emptyList())
    val marcadas by remember(historico) { historico.concluidas() }.collectAsState(initial = emptyList())
    val plano by remember(extras) { extras.planoMatricula() }.collectAsState(initial = emptyList())
    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)
    var escolhendo by remember { mutableStateOf(false) }
    var editandoHorario by remember { mutableStateOf<PlanoMatricula?>(null) }
    val itens = plano.mapNotNull { p -> CatalogoCurso.itens.firstOrNull { it.nome == p.nome }?.let { p to it } }
    val conflitos = Planejador.conflitos(plano.associate { it.nome to (Planejador.ler(it.horarios) ?: emptyList()) })

    PaginaCurso {
        item { CabecalhoTela("Próximo semestre", "Simulação") }
        item { TituloSecao("Próxima matrícula") { BotaoNeutro(onClick = { escolhendo = true }) { Text("Adicionar") } } }
        item {
            CardApp {
                if (itens.isEmpty()) EstadoVazio(Icons.Outlined.EditCalendar, "Monte o plano do próximo semestre e veja choques de horário.") {
                    Button(onClick = { escolhendo = true }) { Text("Escolher matérias") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        NumeroGrande("${itens.size}", if (itens.size == 1) "matéria" else "matérias", modifier = Modifier.weight(1f))
                        NumeroGrande("${itens.sumOf { it.second.creditos }}", "créditos", modifier = Modifier.weight(1f))
                        NumeroGrande("${itens.sumOf { it.second.cargaHoraria }} h", "carga", modifier = Modifier.weight(1f))
                    }
                    conflitos.forEach { (a, b) -> Etiqueta("Choque: $a × $b", Etiquetas.vermelho) }
                    itens.forEach { (p, item) ->
                        val (acesso, faltam) = CatalogoCurso.acesso(item, concluidas, cursando)
                        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { editandoHorario = p }.padding(vertical = 6.dp)) {
                            Text(item.nome, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(plural(item.creditos, "crédito"), if (item.optativa) "optativa" else "obrigatória",
                                    p.horarios.ifBlank { "toque para pôr o horário" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (acesso == Acesso.TRAVADO) Text("Falta: " + faltam.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Etiquetas.vermelho)
                        }
                    }
                }
            }
        }
        item { PainelMetaCr(minhas, metaSalva, guardarMeta, itens.sumOf { it.second.creditos }) }
        item { Folga() }
    }

    if (escolhendo) {
        val jaNoPlano = plano.map { it.nome }.toSet()
        val opcoes = CatalogoCurso.itens.filter { it.nome !in concluidas && it.nome !in cursando && it.nome !in jaNoPlano }
            .map { it to CatalogoCurso.acesso(it, concluidas, cursando).first }
            .sortedWith(compareBy({ it.second.ordinal }, { it.first.periodo ?: 99 }, { it.first.nome }))
        AlertDialog(
            onDismissRequest = { escolhendo = false },
            title = { Text("Adicionar ao plano") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    opcoes.forEach { (item, acesso) ->
                        Row(Modifier.fillMaxWidth().clickable {
                            escolhendo = false
                            escopo.launch { extras.salvarNoPlano(PlanoMatricula(item.nome)) }
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.nome)
                                Text("${item.creditos} cr · " + (item.periodo?.let { "${it}º período" } ?: "optativa"), style = MaterialTheme.typography.bodySmall)
                            }
                            Etiqueta(acesso.rotulo, when (acesso) { Acesso.PODE -> Etiquetas.verde; Acesso.APOS_SEMESTRE -> Etiquetas.amarelo; Acesso.TRAVADO -> Etiquetas.vermelho })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolhendo = false }) { Text("Fechar") } },
        )
    }

    editandoHorario?.let { p ->
        var texto by remember(p.nome) { mutableStateOf(p.horarios) }
        val valido = texto.isBlank() || Planejador.ler(texto) != null
        AlertDialog(
            onDismissRequest = { editandoHorario = null },
            title = { Text(p.nome) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(texto, { texto = it }, label = { Text("Horários (ex.: SEG 8-10; QUA 8-10)") }, isError = !valido, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { editandoHorario = null; escopo.launch { extras.tirarDoPlano(p) } }) { Text("Tirar do plano") }
                }
            },
            confirmButton = {
                TextButton(enabled = valido, onClick = {
                    editandoHorario = null
                    escopo.launch { extras.salvarNoPlano(p.copy(horarios = Planejador.ler(texto)?.let(Planejador::escrever).orEmpty())) }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editandoHorario = null }) { Text("Cancelar") } },
        )
    }
}

/** Meta de CR: média que você precisa nos próximos créditos. A meta fica salva no aparelho. */
@Composable
private fun PainelMetaCr(disciplinas: List<Disciplina>, metaSalva: String, guardarMeta: (String) -> Unit, creditosPlanejados: Int) {
    var meta by remember { mutableStateOf(metaSalva) }
    var creditos by remember(creditosPlanejados) { mutableStateOf(if (creditosPlanejados > 0) creditosPlanejados.toString() else "") }
    val tentativas = disciplinas.mapNotNull(::tentativaCr)
    val cr = MotorCR.calcular(tentativas)
    val metaBd = lerDecimal(meta).getOrNull()?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal.TEN }
    val c = creditos.trim().toIntOrNull()?.takeIf { it > 0 }
    CardApp {
        Text("Meta de CR", style = MaterialTheme.typography.titleMedium)
        Text("CR atual ${crTexto(cr)}", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CampoCheio("Meta", meta, meta.isNotBlank() && metaBd == null, Modifier.weight(1f)) { meta = it; guardarMeta(it) }
            CampoCheio("Próximos créditos", creditos, creditos.isNotBlank() && c == null, Modifier.weight(1f)) { creditos = it }
        }
        if (creditosPlanejados > 0) Text("Créditos do plano de matrícula: $creditosPlanejados", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val precisa = if (metaBd != null && c != null) MotorCR.mediaParaMeta(tentativas, metaBd, c) else null
        when {
            precisa == null -> Text("Digite a meta (até 10) e quantos créditos você vai cursar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            precisa > BigDecimal.TEN -> Text("Inalcançável nesses $c créditos: precisaria de média ${formatarNota(precisa)}.", color = Etiquetas.vermelho, fontWeight = FontWeight.SemiBold)
            precisa <= BigDecimal.ZERO -> Text("Meta garantida com qualquer nota nesses $c créditos.", color = Etiquetas.verde, fontWeight = FontWeight.SemiBold)
            else -> Text("Precisa de média ${formatarNota(precisa)} nesses $c créditos (projeção).", color = if (precisa > BigDecimal(9)) Etiquetas.amarelo else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Campo de fundo cheio, com o nome em cima. */
@Composable
private fun CampoCheio(rotulo: String, valor: String, erro: Boolean, modifier: Modifier, mudar: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = if (erro) c.error else c.onSurfaceVariant)
        TextField(
            valor, mudar, Modifier.fillMaxWidth().semantics { contentDescription = rotulo }, isError = erro, singleLine = true, shape = MaterialTheme.shapes.medium,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = c.surfaceContainerHighest, unfocusedContainerColor = c.surfaceContainerHighest, errorContainerColor = c.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}
