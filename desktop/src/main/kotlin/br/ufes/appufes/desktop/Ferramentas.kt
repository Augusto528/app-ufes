package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Anotacao
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Aula
import br.ufes.appufes.dominio.AgendaEstudo
import br.ufes.appufes.dominio.Busca
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TelaComVoltar(titulo: String, voltar: () -> Unit, conteudo: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(titulo) }, navigationIcon = { IconButton(voltar) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar") } }) },
    ) { conteudo(it) }
}

@Composable
private fun LinhaResultado(icone: ImageVector, cor: Color, titulo: String, detalhe: String, abrir: (() -> Unit)?) {
    CardApp(if (abrir != null) Modifier.clickable(onClick = abrir) else Modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconeRedondo(icone, cor, 36)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                if (detalhe.isNotBlank()) Text(detalhe, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

/** Agenda de estudo automática da semana, montada pelas avaliações com data e pela dificuldade de cada matéria. */
@Composable
fun TelaEstudo(banco: BancoPc, voltar: () -> Unit) {
        val avaliacoes by banco.avaliacoes().todas().collectAsState(initial = emptyList())
    var horas by remember { mutableIntStateOf(EstudoPc.horasPorDia()) }
    var avisos by remember { mutableStateOf(EstudoPc.avisos()) }
    var plano by remember { mutableStateOf<AgendaEstudo.Plano?>(null) }
    LaunchedEffect(avaliacoes, horas) { plano = runCatching { EstudoPc.plano(banco) }.getOrNull() }
    val hoje = LocalDate.now()

    TelaComVoltar("Agenda de estudo", voltar) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                CardApp {
                    Text("Monta blocos de estudo nos dias antes de cada avaliação com data (até 14 dias à frente). " +
                        "Prova ganha mais horas que trabalho, e a matéria em que você precisa de nota maior ganha mais tempo.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Até $horas h por dia", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton(enabled = horas > 1, onClick = { horas--; EstudoPc.mudarHorasPorDia(horas) }) { Text("−") }
                        TextButton(enabled = horas < 8, onClick = { horas++; EstudoPc.mudarHorasPorDia(horas) }) { Text("+") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Aviso de manhã (bandeja)", style = MaterialTheme.typography.titleSmall)
                            Text("Mostra o estudo do dia na bandeja ao abrir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(avisos, { avisos = it; EstudoPc.mudarAvisos(it) })
                    }
                }
            }
            val p = plano ?: return@LazyColumn
            if (p.blocos.isEmpty()) item { CardApp { EstadoVazio(Icons.Outlined.School, "Nenhuma avaliação com data nos próximos 14 dias. Coloque as datas nas matérias para montar a agenda.") } }
            p.blocos.groupBy { it.dia }.forEach { (dia, blocos) ->
                item(key = "d$dia") {
                    TituloSecao((if (dia == hoje) "Hoje · " else if (dia == hoje.plusDays(1)) "Amanhã · " else "") + dia.format(DATA_CURTA)) {
                        Text("${blocos.sumOf { it.horas }} h", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(blocos, key = { "b$dia${it.materia}${it.avaliacao}" }) { b ->
                    CardApp {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("${b.horas} h", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text(b.materia, style = MaterialTheme.typography.titleSmall)
                                Text("${b.avaliacao} " + when (b.faltamDias) { 0 -> "hoje"; 1 -> "amanhã"; else -> "em ${b.faltamDias} dias" },
                                    style = MaterialTheme.typography.bodySmall, color = if (b.faltamDias <= 1) Etiquetas.vermelho else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (p.semEspaco.isNotEmpty()) item {
                CardApp {
                    Text("Não coube no limite diário", style = MaterialTheme.typography.titleSmall, color = Etiquetas.amarelo)
                    p.semEspaco.forEach { (av, h) -> Text("$av: faltam $h h", style = MaterialTheme.typography.bodySmall) }
                    Text("Aumente as horas por dia se quiser cobrir tudo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Folga() }
        }
    }
}

/** Lançar notas: avaliações com data que já passou e ainda estão sem nota (atalho do widget e do painel). */
@Composable
fun TelaLancarNotas(banco: BancoPc, abrirDisciplina: (Long) -> Unit, voltar: () -> Unit) {
    val escopo = rememberCoroutineScope()
    val semestre by banco.semestres().atual().collectAsState(initial = null)
    val materias by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val avaliacoes by banco.avaliacoes().todas().collectAsState(initial = emptyList())
    val hoje = LocalDate.now()
    val doSemestre = materias.filter { it.semestreId == semestre?.id && !it.arquivada }.associateBy { it.id }
    val pendentes = avaliacoes.filter { it.disciplinaId in doSemestre && it.nota == null && it.data != null && !it.data.isAfter(hoje) }.sortedBy { it.data }
    val proximas = avaliacoes.filter { it.disciplinaId in doSemestre && it.nota == null && (it.data == null || it.data.isAfter(hoje)) }
        .sortedWith(compareBy<Avaliacao>({ it.data == null }, { it.data }))

    TelaComVoltar("Lançar notas", voltar) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (pendentes.isEmpty()) item { CardApp { EstadoVazio(Icons.Outlined.TaskAlt, "Nenhuma avaliação passada sem nota.") } }
            else item { TituloSecao("Já aconteceram") }
            items(pendentes, key = { it.id }) { a -> LinhaNota(a, doSemestre[a.disciplinaId]?.nome.orEmpty(), abrirDisciplina) { n -> escopo.launch { banco.avaliacoes().atualizar(comNota(a, n)) } } }
            if (proximas.isNotEmpty()) item { TituloSecao("Próximas") }
            items(proximas, key = { it.id }) { a -> LinhaNota(a, doSemestre[a.disciplinaId]?.nome.orEmpty(), abrirDisciplina) { n -> escopo.launch { banco.avaliacoes().atualizar(comNota(a, n)) } } }
            item { Folga() }
        }
    }
}

/** A nota vem na escala da avaliação (até a nota máxima dela). */
private fun comNota(a: Avaliacao, nota: java.math.BigDecimal) = a.copy(nota = nota, status = StatusAvaliacao.CORRIGIDA)

@Composable
private fun LinhaNota(a: Avaliacao, materia: String, abrirDisciplina: (Long) -> Unit, salvar: (java.math.BigDecimal) -> Unit) {
    var texto by remember(a.id) { mutableStateOf("") }
    val valor = lerDecimal(texto).getOrNull()
    val valido = valor != null && valor >= java.math.BigDecimal.ZERO && valor <= a.notaMaxima
    CardApp {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconeRedondo(Icons.Outlined.EditNote, Etiquetas.laranja, 36)
            Column(Modifier.weight(1f).clickable { abrirDisciplina(a.disciplinaId) }) {
                Text("${a.nome} · $materia", style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Text(listOfNotNull(a.data?.format(DATA_CURTA), "vale ${formatarNota(a.notaMaxima)}").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(texto, { texto = it }, Modifier.width(84.dp), singleLine = true, placeholder = { Text("nota") },
                isError = texto.isNotBlank() && !valido, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            FilledTonalButton(enabled = valido, onClick = { salvar(valor!!); texto = "" }) { Text("OK") }
        }
    }
}

