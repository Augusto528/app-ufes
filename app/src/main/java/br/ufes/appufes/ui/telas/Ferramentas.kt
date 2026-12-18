package br.ufes.appufes.ui.telas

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Anotacao
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.DadosEstudo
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

/** Busca em matérias, avaliações, anexos, horas complementares e calendário da UFES. */
@Composable
fun TelaBusca(banco: BancoApp, abrirDisciplina: (Long) -> Unit, voltar: () -> Unit) {
    var consulta by rememberSaveable { mutableStateOf("") }
    val materias by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val semestres by banco.semestres().todos().collectAsState(initial = emptyList())
    val avaliacoes by banco.avaliacoes().todas().collectAsState(initial = emptyList())
    val anexos by banco.extras().todasAnotacoes().collectAsState(initial = emptyList())
    val arquivos by banco.extras().arquivos().collectAsState(initial = emptyList())
    val atividades by banco.extras().atividades().collectAsState(initial = emptyList())
    var editando by remember { mutableStateOf<Anotacao?>(null) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    val nomes = materias.associate { it.id to it.nome }
    val nomeSemestre = semestres.associate { it.id to it.nome }
    val q = consulta

    TelaComVoltar("Buscar", voltar) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(q, { consulta = it }, Modifier.fillMaxWidth().focusRequester(foco), singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Matéria, avaliação, anotação, evento…") })
            }
            if (q.isBlank()) return@LazyColumn
            val ms = materias.filter { Busca.combina(q, it.nome, it.codigo, it.professor, it.observacoes) }
            val avs = avaliacoes.filter { Busca.combina(q, it.nome, it.observacoes, it.tipo.rotulo, nomes[it.disciplinaId]) }
            val ans = anexos.filter { a -> Busca.combina(q, a.titulo, a.texto, a.disciplinaId?.let(nomes::get), arquivos.filter { it.anotacaoId == a.id }.joinToString(" ") { it.nome }) }
            val ats = atividades.filter { Busca.combina(q, it.descricao, it.categoria) }
            val evs = CalendarioUfes.eventos.filter { Busca.combina(q, it.nome) }
            if (ms.isEmpty() && avs.isEmpty() && ans.isEmpty() && ats.isEmpty() && evs.isEmpty()) item {
                EstadoVazio(Icons.Outlined.Search, "Nada encontrado para \"$q\".")
            }
            if (ms.isNotEmpty()) item { TituloSecao("Matérias") }
            items(ms, key = { "m${it.id}" }) { d ->
                LinhaResultado(Icons.Outlined.MenuBook, MaterialTheme.colorScheme.primary, d.nome,
                    listOfNotNull(nomeSemestre[d.semestreId], d.codigo.ifBlank { null }, d.professor.ifBlank { null }, d.situacao.rotulo).joinToString(" · ")) { abrirDisciplina(d.id) }
            }
            if (avs.isNotEmpty()) item { TituloSecao("Avaliações") }
            items(avs, key = { "a${it.id}" }) { a ->
                LinhaResultado(Icons.Outlined.Event, Etiquetas.amarelo, "${a.nome} · ${nomes[a.disciplinaId].orEmpty()}",
                    listOfNotNull(a.data?.format(DATA_LONGA), a.nota?.let { "nota ${formatarNota(it)}" } ?: "sem nota").joinToString(" · ")) { abrirDisciplina(a.disciplinaId) }
            }
            if (ans.isNotEmpty()) item { TituloSecao("Anexos") }
            items(ans, key = { "n${it.id}" }) { a ->
                LinhaResultado(Icons.Outlined.AttachFile, Etiquetas.azul, a.titulo.ifBlank { a.texto.take(60) }.ifBlank { "Anexo" },
                    listOfNotNull(a.disciplinaId?.let(nomes::get) ?: "Geral", (a.dataAula ?: a.criadaEm).format(DATA_LONGA)).joinToString(" · ")) { editando = a }
            }
            if (ats.isNotEmpty()) item { TituloSecao("Horas complementares") }
            items(ats, key = { "h${it.id}" }) { a -> LinhaResultado(Icons.Outlined.TaskAlt, Etiquetas.verde, a.descricao, "${a.horas} h", null) }
            if (evs.isNotEmpty()) item { TituloSecao("Calendário da UFES") }
            items(evs, key = { "e${it.nome}${it.inicio}" }) { e ->
                LinhaResultado(Icons.Outlined.CalendarMonth, Etiquetas.roxo, e.nome,
                    e.inicio.format(DATA_LONGA) + if (e.fim != e.inicio) " a " + e.fim.format(DATA_LONGA) else "", null)
            }
            item { Folga() }
        }
    }
    editando?.let { a -> EditorAnexo(banco, a, arquivos.filter { it.anotacaoId == a.id }) { editando = null } }
}

/** Agenda de estudo automática da semana, montada pelas avaliações com data e pela dificuldade de cada matéria. */
@Composable
fun TelaEstudo(banco: BancoApp, voltar: () -> Unit) {
    val ctx = LocalContext.current
    val avaliacoes by banco.avaliacoes().todas().collectAsState(initial = emptyList())
    var horas by remember { mutableIntStateOf(DadosEstudo.horasPorDia(ctx)) }
    var avisos by remember { mutableStateOf(DadosEstudo.avisos(ctx)) }
    var plano by remember { mutableStateOf<AgendaEstudo.Plano?>(null) }
    LaunchedEffect(avaliacoes, horas) { plano = runCatching { DadosEstudo.plano(ctx, banco) }.getOrNull() }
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
                        TextButton(enabled = horas > 1, onClick = { horas--; DadosEstudo.mudarHorasPorDia(ctx, horas) }) { Text("−") }
                        TextButton(enabled = horas < 8, onClick = { horas++; DadosEstudo.mudarHorasPorDia(ctx, horas) }) { Text("+") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Lembrete de manhã", style = MaterialTheme.typography.titleSmall)
                            Text("Uma notificação com o estudo do dia", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(avisos, { avisos = it; DadosEstudo.mudarAvisos(ctx, it) })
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
fun TelaLancarNotas(banco: BancoApp, abrirDisciplina: (Long) -> Unit, voltar: () -> Unit) {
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

/** Links da UFES que o aluno usa sempre; abrem no navegador. */
@Composable
fun TelaLinks(voltar: () -> Unit) {
    val abrir = androidx.compose.ui.platform.LocalUriHandler.current
    TelaComVoltar("Links da UFES", voltar) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(br.ufes.appufes.dominio.LinksUfes.todos, key = { it.url }) { l ->
                Card(Modifier.fillMaxWidth().clickable { runCatching { abrir.openUri(l.url) } }) {
                    Column(Modifier.padding(16.dp)) {
                        Text(l.nome, style = MaterialTheme.typography.titleMedium)
                        Text(l.descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
