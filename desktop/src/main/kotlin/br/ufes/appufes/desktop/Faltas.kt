package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.*
import androidx.compose.material3.FilledTonalButton

import androidx.compose.material.icons.outlined.CalendarViewWeek

import androidx.compose.material.icons.outlined.EventBusy

import androidx.compose.material.icons.Icons

import androidx.compose.ui.draw.clip


import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.clickable

import androidx.compose.foundation.background

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Feriado
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Aba Faltas: registrar aulas, ver a grade da semana e cadastrar feriados e recessos. */
@Composable
fun TelaFaltas(banco: BancoPc, abrirDisciplina: (Long) -> Unit) {
    val escopo = rememberCoroutineScope()
    val freq = banco.frequencia()
    val atual by banco.semestres().atual().collectAsState(initial = null)
    val sid = atual?.id
    val disciplinas by remember(sid) { sid?.let { banco.disciplinas().doSemestre(it, false) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val aulas by remember(sid) { sid?.let { freq.aulasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val horarios by remember(sid) { sid?.let { freq.horariosDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val feriados by freq.feriados().collectAsState(initial = emptyList())
    var novoFeriado by remember { mutableStateOf(false) }
    var removerFeriado by remember { mutableStateOf<Feriado?>(null) }

    val nomes = disciplinas.associate { it.id to it.nome }
    val agora = LocalDateTime.now()
    val hoje = agora.toLocalDate()
    // Aula sem marcação conta como presença; só marque as faltas.
    val validas = aulas.filter { it.disciplinaId in nomes && it.estado != EstadoAula.CANCELADA }
    val deHoje = validas.filter { it.data == hoje }.sortedBy { it.inicio }
    val passadasPorMateria = validas.filter { it.data < hoje }.sortedByDescending { it.data }.groupBy { it.disciplinaId }
    val proxima = validas.filter { it.data > hoje && it.estado != EstadoAula.NAO_ACONTECEU }.minWithOrNull(compareBy({ it.data }, { it.inicio }))

    // Feriados e recessos oficiais do semestre entram sozinhos, uma vez por semestre (remover depois continua valendo).
    androidx.compose.runtime.LaunchedEffect(atual?.id, atual?.nome) {
        val s = atual ?: return@LaunchedEffect
        val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/feriados_auto")
        if (prefs.getBoolean(s.nome, false)) return@LaunchedEffect
        val periodo = (s.inicio to s.fim).takeIf { it.first != null && it.second != null }?.let { it.first!! to it.second!! } ?: CalendarioUfes.periodo(s.nome)
            ?: return@LaunchedEffect
        val ja = freq.listaFeriados()
        CalendarioUfes.diasSemAula(periodo.first, periodo.second).filter { o -> ja.none { it.inicio == o.inicio && it.fim == o.fim } }
            .forEach { o -> freq.adicionarFeriado(Feriado(descricao = o.nome, inicio = o.inicio, fim = o.fim)) }
        prefs.putBoolean(s.nome, true)
    }

    Box(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.tertiary), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { TituloTela("Faltas", "Marque só as faltas. Aula sem marcação conta como presença.") }
            if (atual == null) {
                item { EstadoVazio(Icons.Outlined.EventBusy, "Crie um semestre e marque-o como atual na aba Matérias.") }
                return@LazyColumn
            }
            item {
                TituloSecao("Hoje") {
                    val semFalta = deHoje.filter { it.estado != EstadoAula.NAO_ACONTECEU && !MotorFrequencia.faltaRegistrada(it.info()) }
                    if (semFalta.size > 1) FilledTonalButton(onClick = { escopo.launch { semFalta.forEach { freq.atualizarAula(marcarFalta(it, true)) } } }) {
                        Text("Faltei hoje")
                    }
                }
            }
            if (deHoje.isEmpty()) item {
                CardApp {
                    Text("Sem aula hoje", style = MaterialTheme.typography.titleMedium)
                    proxima?.let { p ->
                        Text("Próxima: ${p.data.format(DATA_CURTA)} às ${hora(p.inicio)} · ${nomes[p.disciplinaId]}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(deHoje, key = { "r${it.id}" }) { a ->
                CardApp { LinhaPresenca(a, nomes[a.disciplinaId] ?: "", { nova -> escopo.launch { freq.atualizarAula(nova) } }) }
            }

            if (disciplinas.isNotEmpty()) item { TituloSecao("Por matéria") }
            disciplinas.forEach { d ->
                val lista = passadasPorMateria[d.id].orEmpty()
                val todas = validas.filter { it.disciplinaId == d.id }
                val r = if (todas.isEmpty()) null else MotorFrequencia.calcular(todas.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, 0.8)
                item(key = "p${d.id}") { CardFaltas(d.nome, r, lista, { nova -> escopo.launch { freq.atualizarAula(nova) } }) }
            }

            item { TituloSecao("Grade da semana") }
            item {
                if (horarios.isEmpty()) CardApp { EstadoVazio(Icons.Outlined.CalendarViewWeek, "Nenhum horário. Importe o PDF de horário na aba Matérias.") }
                else GradeSemana(horarios, nomes, abrirDisciplina)
            }
            item {
                Secao("Feriados e recessos", if (feriados.isEmpty()) "nenhum" else plural(feriados.size, "dia sem aula", "períodos sem aula")) {
                    Text("Os oficiais da UFES entram sozinhos. Aulas nesses dias deixam de existir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    feriados.sortedBy { it.inicio }.forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.descricao, fontWeight = FontWeight.SemiBold)
                                Text(f.inicio.format(DATA_LONGA) + if (f.fim != f.inicio) " a ${f.fim.format(DATA_LONGA)}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { removerFeriado = f }) { Text("Remover") }
                        }
                    }
                    TextButton(onClick = { novoFeriado = true }) { Text("Adicionar feriado ou recesso") }
                }
            }
            item { Folga() }
        }
    }

    if (novoFeriado) {
        var desc by remember { mutableStateOf("") }
        var ini by remember { mutableStateOf(LocalDate.now().format(DATA_LONGA)) }
        var fim by remember { mutableStateOf("") }
        val dIni = lerData(ini)
        val dFim = if (fim.isBlank()) dIni else lerData(fim)
        AlertDialog(
            onDismissRequest = { novoFeriado = false },
            title = { Text("Feriado ou recesso") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(desc, { desc = it }, label = { Text("Descrição") }, singleLine = true)
                    OutlinedTextField(ini, { ini = it }, label = { Text("Início (dd/mm/aaaa)") }, isError = dIni == null, singleLine = true)
                    OutlinedTextField(fim, { fim = it }, label = { Text("Fim (vazio = um dia)") }, isError = dFim == null || (dIni != null && dFim < dIni), singleLine = true)
                    Text("Aulas previstas e ainda sem registro nesse período são removidas. Aulas já registradas não mudam.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(enabled = desc.isNotBlank() && dIni != null && dFim != null && dFim >= dIni, onClick = {
                    escopo.launch { freq.adicionarFeriado(Feriado(descricao = desc.trim(), inicio = dIni!!, fim = dFim!!)) }
                    novoFeriado = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { novoFeriado = false }) { Text("Cancelar") } },
        )
    }
    removerFeriado?.let { f ->
        AlertDialog(
            onDismissRequest = { removerFeriado = null },
            title = { Text("Remover ${f.descricao}?") },
            text = { Text("As aulas desse período voltam a ser previstas.") },
            confirmButton = { TextButton(onClick = { escopo.launch { freq.removerFeriado(f) }; removerFeriado = null }) { Text("Remover") } },
            dismissButton = { TextButton(onClick = { removerFeriado = null }) { Text("Cancelar") } },
        )
    }
}

/** Card da matéria: barra do limite de faltas, quanto ainda pode faltar e as aulas passadas recolhidas. */
@Composable
private fun CardFaltas(nome: String, r: br.ufes.appufes.dominio.ResultadoFrequencia?, passadas: List<br.ufes.appufes.data.Aula>, salvar: (br.ufes.appufes.data.Aula) -> Unit) {
    var aberta by androidx.compose.runtime.saveable.rememberSaveable(nome) { mutableStateOf(false) }
    val cor = when (r?.situacao) {
        null, br.ufes.appufes.dominio.SituacaoFrequencia.OK -> br.ufes.appufes.ui.theme.Etiquetas.verde
        br.ufes.appufes.dominio.SituacaoFrequencia.REPROVADO -> br.ufes.appufes.ui.theme.Etiquetas.vermelho
        else -> br.ufes.appufes.ui.theme.Etiquetas.amarelo
    }
    CardApp(Modifier.clickable { aberta = !aberta }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
            Text(if (r == null) "—" else "${r.faltasRegistradas}/${r.limite} h", style = MaterialTheme.typography.titleMedium, color = cor)
        }
        if (r != null) {
            BarraProgresso(if (r.limite == 0) 0f else (r.faltasRegistradas + r.faltasIncertas).toFloat() / r.limite, cor)
            Text(
                if (r.situacao == br.ufes.appufes.dominio.SituacaoFrequencia.REPROVADO) "Limite de faltas excedido"
                else "Pode faltar mais ${r.faltasRestantes} h" + (if (r.faltasIncertas > 0) " (contando ${r.faltasIncertas} h incertas)" else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else Text("Sem aulas na grade.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (passadas.isNotEmpty()) {
            Text((if (aberta) "Ocultar " else "Ver ") + plural(passadas.size, "aula passada", "aulas passadas"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (aberta) passadas.forEach { a -> LinhaPresenca(a, null, salvar) }
        }
    }
}

/** Grade visual: colunas = dias com aula, linhas = horários; toque abre a matéria. */
@Composable
private fun GradeSemana(horarios: List<br.ufes.appufes.data.Horario>, nomes: Map<Long, String>, abrir: (Long) -> Unit) {
    val dias = horarios.map { it.diaSemana }.distinct().sorted()
    val faixas = horarios.map { it.inicio to it.fim }.distinct().sortedBy { it.first }
    val cores = listOf(br.ufes.appufes.ui.theme.Etiquetas.verde, br.ufes.appufes.ui.theme.Etiquetas.azul, br.ufes.appufes.ui.theme.Etiquetas.roxo,
        br.ufes.appufes.ui.theme.Etiquetas.laranja, br.ufes.appufes.ui.theme.Etiquetas.rosa, br.ufes.appufes.ui.theme.Etiquetas.amarelo)
    val corDe = nomes.keys.sorted().withIndex().associate { (i, id) -> id to cores[i % cores.size] }
    val hojeDia = LocalDate.now().dayOfWeek
    CardApp {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(44.dp))
            dias.forEach { d ->
                Text(
                    d.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR).take(3).replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = if (d == hojeDia) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        faixas.forEach { (ini, fim) ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(hora(ini), Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                dias.forEach { d ->
                    val h = horarios.firstOrNull { it.diaSemana == d && it.inicio == ini && it.fim == fim }
                    val cor = h?.let { corDe[it.disciplinaId] } ?: androidx.compose.ui.graphics.Color.Transparent
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.small)
                            .background(if (h == null) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f) else cor.copy(alpha = 0.22f))
                            .let { m -> if (h != null) m.clickable { abrir(h.disciplinaId) } else m }.padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (h != null) Text(abreviar(nomes[h.disciplinaId] ?: ""), style = MaterialTheme.typography.labelSmall, color = cor, maxLines = 3,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Nome curto para a grade: "Circuitos Elétricos II" vira "Circ. Elét. II". */
private fun abreviar(nome: String) = nome.split(' ').filter { it.length > 2 || it.uppercase() == it }
    .joinToString(" ") { if (it.length > 6 && it.uppercase() != it) it.take(4) + "." else it }

/** Card que abre e fecha (a Secao do celular, sem o estado salvo entre telas). */
@Composable
private fun Secao(titulo: String, resumo: String, conteudo: @Composable () -> Unit) {
    var aberta by remember { mutableStateOf(false) }
    CardApp(Modifier.clickable { aberta = !aberta }) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        if (resumo.isNotBlank()) Text(resumo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (aberta) Column(Modifier.clickable(enabled = false) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
    }
}
