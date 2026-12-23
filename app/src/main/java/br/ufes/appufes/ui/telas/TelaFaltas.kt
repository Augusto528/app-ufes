package br.ufes.appufes.ui.telas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.Feriado
import br.ufes.appufes.data.FrequenciaDao
import br.ufes.appufes.data.Horario
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.SituacaoFrequencia
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Aba Faltas, igual no celular e no PC. [feriadosJaEntraram] diz se os feriados oficiais do semestre já foram incluídos uma vez. */
@Composable
fun TelaFaltas(
    semestres: SemestreDao, materias: DisciplinaDao, freq: FrequenciaDao, alerta: Double,
    feriadosJaEntraram: (semestre: String) -> Boolean, guardarFeriados: (semestre: String) -> Unit, abrirDisciplina: (Long) -> Unit,
) {
    val escopo = rememberCoroutineScope()
    val atual by remember(semestres) { semestres.atual() }.collectAsState(initial = null)
    val sid = atual?.id
    val disciplinas by remember(sid) { sid?.let { materias.doSemestre(it, false) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val aulas by remember(sid) { sid?.let { freq.aulasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val horarios by remember(sid) { sid?.let { freq.horariosDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val feriados by remember(freq) { freq.feriados() }.collectAsState(initial = emptyList())
    var novoFeriado by remember { mutableStateOf(false) }
    var removerFeriado by remember { mutableStateOf<Feriado?>(null) }

    val nomes = disciplinas.associate { it.id to it.nome }
    val cores = coresDasMaterias(nomes.keys)
    val agora = LocalDateTime.now()
    val hoje = agora.toLocalDate()
    // Aula sem marcação conta como presença; só marque as faltas.
    val validas = aulas.filter { it.disciplinaId in nomes && it.estado != EstadoAula.CANCELADA }
    val resultados = disciplinas.associate { d ->
        val dela = validas.filter { it.disciplinaId == d.id }
        d.id to if (dela.isEmpty()) null else MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, alerta)
    }
    val salvar: (Aula) -> Unit = { nova -> escopo.launch { freq.atualizarAula(nova) } }

    // Feriados e recessos oficiais do semestre entram sozinhos, uma vez por semestre (remover depois continua valendo).
    LaunchedEffect(atual?.id, atual?.nome) {
        val s = atual ?: return@LaunchedEffect
        if (feriadosJaEntraram(s.nome)) return@LaunchedEffect
        val periodo = (s.inicio to s.fim).takeIf { it.first != null && it.second != null }?.let { it.first!! to it.second!! } ?: CalendarioUfes.periodo(s.nome)
            ?: return@LaunchedEffect
        val ja = freq.listaFeriados()
        CalendarioUfes.diasSemAula(periodo.first, periodo.second).filter { o -> ja.none { it.inicio == o.inicio && it.fim == o.fim } }
            .forEach { o -> freq.adicionarFeriado(Feriado(descricao = o.nome, inicio = o.inicio, fim = o.fim)) }
        guardarFeriados(s.nome)
    }

    BoxWithConstraints(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.TopCenter) {
        val largo = maxWidth >= 700.dp
        LazyColumn(
            Modifier.widthIn(max = 1040.dp).fillMaxWidth().statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = if (largo) 32.dp else 16.dp, vertical = if (largo) 28.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CabecalhoTela("Faltas", atual?.nome ?: "Nenhum semestre atual") {
                    val semFalta = aulasDeHojeSemFalta(aulas, nomes.keys, hoje)
                    if (semFalta.isNotEmpty()) Button({ escopo.launch { semFalta.forEach { freq.atualizarAula(marcarFalta(it, true)) } } }) {
                        Text("Faltei hoje", fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (atual == null) {
                item { EstadoVazio(Icons.Outlined.EventBusy, "Crie um semestre e marque-o como atual na aba Matérias.") }
                return@LazyColumn
            }
            item { NumerosFaltas(diasComFalta(validas).size, disciplinas.mapNotNull { d -> resultados[d.id]?.let { d.nome to it } }) }
            item { CalendarioFaltas(validas, nomes, feriados, hoje, largo) }

            if (disciplinas.isNotEmpty()) item {
                Secao("Por matéria", "${plural(disciplinas.size, "matéria")} · toque para ver as aulas", comecaAberta = true) {
                    disciplinas.chunked(if (largo) 2 else 1).forEach { linha ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            linha.forEach { d ->
                                // Hoje entra na lista: é onde se marca ou desmarca uma aula só.
                                val dadas = validas.filter { it.disciplinaId == d.id && it.data <= hoje }.sortedWith(compareByDescending<Aula> { it.data }.thenByDescending { it.inicio })
                                Box(Modifier.weight(1f)) { FaltasPorMateria(d.nome, cores[d.id] ?: MaterialTheme.colorScheme.primary, resultados[d.id], dadas, salvar) }
                            }
                            if (largo && linha.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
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

/** Dias de falta, folga da matéria mais apertada e quantas pedem atenção. */
@Composable
private fun NumerosFaltas(dias: Int, resultados: List<Pair<String, ResultadoFrequencia>>) {
    val apertada = resultados.filter { it.second.situacao != SituacaoFrequencia.REPROVADO }.minByOrNull { it.second.faltasRestantes }
    val atencao = resultados.count { it.second.situacao != SituacaoFrequencia.OK }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val m = Modifier.weight(1f).fillMaxHeight()
        NumeroFaltas("$dias", (if (dias == 1) "dia" else "dias") + " de falta", MaterialTheme.colorScheme.onSurface, m)
        apertada?.let { (nome, r) ->
            NumeroFaltas("${r.podeFaltarEncontros}", (if (r.podeFaltarEncontros == 1) "dia" else "dias") + " de folga em ${abreviarNome(nome)}", textoPodeFaltar(r).second, m)
        }
        NumeroFaltas("$atencao", (if (atencao == 1) "matéria" else "matérias") + " em atenção", if (atencao > 0) Etiquetas.amarelo else Etiquetas.verde, m)
    }
}

@Composable
private fun NumeroFaltas(valor: String, rotulo: String, cor: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(valor, style = MaterialTheme.typography.titleLarge, fontSize = 22.sp, color = cor)
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Mês só com dois sinais: dia com falta e dia sem aula. Tocar num deles diz o que houve; não se marca falta por aqui. */
@Composable
fun CalendarioFaltas(aulas: List<Aula>, nomes: Map<Long, String>, feriados: List<Feriado>, hoje: LocalDate, largo: Boolean) {
    val c = MaterialTheme.colorScheme
    var mes by remember { mutableStateOf(YearMonth.from(hoje)) }
    var escolhido by remember { mutableStateOf<LocalDate?>(null) }
    val faltas = aulas.filter { it.estado != EstadoAula.CANCELADA && MotorFrequencia.faltaRegistrada(it.info()) }.groupBy { it.data }
    fun semAula(d: LocalDate) = feriados.firstOrNull { d >= it.inicio && d <= it.fim }?.descricao
    CardApp {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(mes.month.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercase() } + " de ${mes.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontSize = 18.sp)
            BotaoMes("‹", "Mês anterior") { mes = mes.minusMonths(1); escolhido = null }
            BotaoMes("Hoje", "Voltar para hoje") { mes = YearMonth.from(hoje); escolhido = null }
            BotaoMes("›", "Próximo mês") { mes = mes.plusMonths(1); escolhido = null }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach {
                    Text(it, Modifier.weight(1f).padding(vertical = 2.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            val vazios = mes.atDay(1).dayOfWeek.value % 7
            (List<LocalDate?>(vazios) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }).chunked(7).forEach { semana ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (semana + List(7 - semana.size) { null }).forEach { dia ->
                        if (dia == null) Spacer(Modifier.weight(1f))
                        else DiaFaltas(dia, dia == hoje, faltas[dia].orEmpty().size, semAula(dia), dia == escolhido, largo, Modifier.weight(1f).fillMaxHeight()) { escolhido = if (escolhido == dia) null else dia }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legenda("dia com falta", Modifier.background(Etiquetas.vermelho.copy(alpha = 0.34f)))
            Legenda("dia sem aula", Modifier.background(c.surfaceContainerHigh).hachura(c.onSurface.copy(alpha = 0.10f)))
        }
        escolhido?.let { dia ->
            HorizontalDivider(color = c.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(dia.format(DIA_ESCRITO).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                val delas = faltas[dia].orEmpty()
                semAula(dia)?.let { Text("Sem aula: $it", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                if (delas.isNotEmpty()) Text("Faltou em ${delas.map { nomes[it.disciplinaId] }.distinct().joinToString(" e ")} (${delas.sumOf { it.unidades }} h)", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

private val DIA_ESCRITO = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT_BR)

@Composable
fun BotaoMes(texto: String, descricao: String, clique: () -> Unit) {
    Box(
        Modifier.defaultMinSize(38.dp, 36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(onClick = clique).semantics { contentDescription = descricao }.padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Legenda(texto: String, fundo: Modifier) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).then(fundo))
    Text(texto, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DiaFaltas(dia: LocalDate, hoje: Boolean, faltas: Int, semAula: String?, escolhido: Boolean, largo: Boolean, modifier: Modifier, clique: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sinal = faltas > 0 || semAula != null
    val fimDeSemana = dia.dayOfWeek >= DayOfWeek.SATURDAY && !sinal && !hoje
    val descricao = "${dia.dayOfMonth}: " + listOfNotNull(semAula?.let { "sem aula, $it" }, if (faltas > 0) plural(faltas, "falta") else null).joinToString(" · ")
    Column(
        modifier.alpha(if (fimDeSemana) 0.55f else 1f).defaultMinSize(minHeight = if (largo) 64.dp else 52.dp).clip(MaterialTheme.shapes.small)
            .background(c.surfaceContainerHigh)
            .let { m -> if (semAula != null) m.hachura(c.onSurface.copy(alpha = 0.07f)) else m }
            .let { m -> if (faltas > 0) m.background(Etiquetas.vermelho.copy(alpha = 0.34f)) else m }
            .let { m -> if (escolhido) m.border(2.dp, c.onSurface, MaterialTheme.shapes.small) else m }
            .let { m -> if (sinal) m.clickable(onClick = clique).semantics(mergeDescendants = true) { contentDescription = descricao } else m }
            .padding(if (largo) 6.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            "${dia.dayOfMonth}", if (hoje) Modifier.background(c.primary, CircleShape).padding(horizontal = 7.dp) else Modifier.padding(horizontal = 3.dp),
            style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if (hoje) c.onPrimary else c.onSurface,
        )
        if (largo) {
            semAula?.let { Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = c.onSurfaceVariant, maxLines = 2) }
            if (faltas > 0) Text(plural(faltas, "falta"), style = MaterialTheme.typography.labelSmall, color = lerp(Etiquetas.vermelho, c.onSurface, 0.4f), maxLines = 1)
        }
    }
}

/** Listras diagonais dos dias sem aula. */
fun Modifier.hachura(cor: Color): Modifier = drawBehind {
    val passo = 10.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(cor, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = passo / 2 * 0.72f)
        x += passo
    }
}

/** Matéria com a borda e a barra na cor da grade; tocar mostra as aulas dadas, para marcar ou desmarcar uma falta. */
@Composable
private fun FaltasPorMateria(nome: String, cor: Color, r: ResultadoFrequencia?, dadas: List<Aula>, salvar: (Aula) -> Unit) {
    var aberta by rememberSaveable(nome) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cor).padding(start = 4.dp)
            .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).animateContentSize()
            .clickable(enabled = dadas.isNotEmpty()) { aberta = !aberta }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val titulo = @Composable { Text(nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold) }
        if (r == null) {
            titulo()
            Text("Sem aulas na grade.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else FaltasDaMateria(r, cor, diasComFalta(dadas).size, titulo)
        if (aberta) dadas.forEach { a -> LinhaPresenca(a, null, salvar) }
    }
}

/** Grade visual: colunas = dias com aula, linhas = horários; toque abre a matéria. */
@Composable
private fun GradeSemana(horarios: List<Horario>, nomes: Map<Long, String>, abrir: (Long) -> Unit) {
    val dias = horarios.map { it.diaSemana }.distinct().sorted()
    val faixas = horarios.map { it.inicio to it.fim }.distinct().sortedBy { it.first }
    val corDe = coresDasMaterias(nomes.keys)
    val hojeDia = LocalDate.now().dayOfWeek
    CardApp {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(44.dp))
            dias.forEach { d ->
                Text(
                    d.getDisplayName(TextStyle.SHORT, PT_BR).take(3).replaceFirstChar { it.uppercase() },
                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = if (d == hojeDia) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        faixas.forEach { (ini, fim) ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(hora(ini), Modifier.width(44.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                dias.forEach { d ->
                    val h = horarios.firstOrNull { it.diaSemana == d && it.inicio == ini && it.fim == fim }
                    val cor = h?.let { corDe[it.disciplinaId] } ?: Color.Transparent
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.small)
                            .background(if (h == null) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f) else cor.copy(alpha = 0.22f))
                            .let { m -> if (h != null) m.clickable { abrir(h.disciplinaId) } else m }.padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (h != null) Text(abreviarNome(nomes[h.disciplinaId] ?: ""), style = MaterialTheme.typography.labelSmall, color = cor, maxLines = 3,
                            textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
