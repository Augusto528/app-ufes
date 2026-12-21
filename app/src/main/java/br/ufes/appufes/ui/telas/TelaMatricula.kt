package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorOferta
import br.ufes.appufes.data.Oferta
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.Chance
import br.ufes.appufes.dominio.LeitorOferta
import br.ufes.appufes.dominio.Matricula
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.Planejador
import br.ufes.appufes.dominio.PlanoFormatura
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek

/** Aba Matrícula: montar o horário do próximo semestre pela oferta, obrigatórias por período e optativas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaMatricula(banco: BancoApp) {
    var aba by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().fundoTela(Etiquetas.roxo).statusBarsPadding()) {
        PrimaryTabRow(aba, containerColor = Color.Transparent) {
            listOf("Horário", "Formatura", "Obrigatórias", "Optativas").forEachIndexed { i, t -> Tab(aba == i, { aba = i }, text = { Text(t, maxLines = 1) }) }
        }
        when (aba) {
            0 -> MontarHorario(banco)
            1 -> TelaFormatura(banco)
            2 -> TelaObrigatorias(banco)
            else -> TelaOptativas(banco, embutida = true)
        }
    }
}

/** O que você já fez, o que está cursando e a chance de passar em cada matéria em curso (nomes da matriz). */
private data class SituacaoAtual(val concluidas: Set<String>, val cursando: Set<String>, val chances: Map<String, Chance>, val semestres: Int) {
    val provaveis get() = chances.filterValues { it.provavel }.keys
}

@Composable
private fun situacaoAtual(banco: BancoApp): SituacaoAtual {
    val minhas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val marcadas by banco.historico().concluidas().collectAsState(initial = emptyList())
    val semestre by banco.semestres().atual().collectAsState(initial = null)
    val avaliacoes by remember(semestre?.id) { semestre?.id?.let { banco.avaliacoes().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val categorias by remember(semestre?.id) { semestre?.id?.let { banco.categorias().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val extras by remember(semestre?.id) { semestre?.id?.let { banco.categorias().extrasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)
    val chances = minhas.filter { it.situacao == SituacaoDisciplina.CURSANDO && !it.arquivada }.mapNotNull { d ->
        val nome = CatalogoCurso.buscar(d.codigo, d.nome)?.nome ?: return@mapNotNull null
        nome to if (d.semestreId != semestre?.id) Chance.SEM_NOTAS
        else Chance.de(MotorNotas.calcular(avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, categorias, extras)))
    }.toMap()
    return SituacaoAtual(concluidas, cursando, chances, minhas.map { it.semestreId }.distinct().size)
}

private fun corChance(c: Chance) = when (c) {
    Chance.APROVADO, Chance.QUASE_GARANTIDO -> Etiquetas.verde
    Chance.ALTA -> Etiquetas.azul
    Chance.BAIXA -> Etiquetas.amarelo
    Chance.REPROVADO -> Etiquetas.vermelho
    Chance.SEM_NOTAS -> Color.Gray
}

private fun corStatus(s: Matricula.Status) = when (s) {
    Matricula.Status.LIBERADA -> Etiquetas.verde
    Matricula.Status.SE_PASSAR -> Etiquetas.azul
    Matricula.Status.TRAVADA -> Etiquetas.vermelho
    Matricula.Status.CURSANDO -> Etiquetas.amarelo
    Matricula.Status.FEITA, Matricula.Status.SEM_REGRAS -> Color.Gray
}

private val CORES_GRADE = listOf(Etiquetas.verde, Etiquetas.azul, Etiquetas.roxo, Etiquetas.laranja, Etiquetas.rosa, Etiquetas.amarelo)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MontarHorario(banco: BancoApp) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val salva by banco.ofertas().ultima().collectAsState(initial = null)
    val sit = situacaoAtual(banco)
    var contarProvaveis by rememberSaveable { mutableStateOf(true) }
    var periodo by rememberSaveable(sit.semestres) { mutableIntStateOf((sit.semestres + 1).coerceIn(1, 10)) }
    // Pastas abertas: "O-LIBERADA", "P-FEITA"... (O = obrigatórias, P = optativas). Liberadas começam abertas.
    // Matérias recolhidas em card pequeno (guardadas no aparelho).
    val prefs = remember { ctx.getSharedPreferences("matricula", android.content.Context.MODE_PRIVATE) }
    var recolhidas by remember { mutableStateOf(prefs.getStringSet("recolhidas", emptySet())!!.toSet()) }
    fun alternarRecolhida(codigo: String) {
        recolhidas = if (codigo in recolhidas) recolhidas - codigo else recolhidas + codigo
        prefs.edit().putStringSet("recolhidas", recolhidas).apply()
    }
    var abertas by rememberSaveable { mutableStateOf(setOf("O-LIBERADA", "P-LIBERADA")) }
    var lendo by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lendo = true
            escopo.launch {
                runCatching { withContext(Dispatchers.IO) { ImportadorOferta.salvar(banco, ImportadorOferta.lerPdf(ctx, uri), salva) } }
                    .onFailure { erro = it.message ?: "Não consegui ler este PDF." }
                lendo = false
            }
        }
    }
    if (lendo) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Lendo a oferta…") }, text = { CircularProgressIndicator() })
    erro?.let { AlertDialog(onDismissRequest = { erro = null }, title = { Text("Importar oferta") }, text = { Text(it) }, confirmButton = { TextButton({ erro = null }) { Text("OK") } }) }

    val s = salva
    val oferta = remember(s?.dados) { s?.oferta }
    val escolhas = s?.turmasEscolhidas.orEmpty()
    val itens = remember(oferta, sit, contarProvaveis) {
        oferta?.let { Matricula.avaliar(it.disciplinas, sit.concluidas, sit.cursando, sit.provaveis, contarProvaveis) }.orEmpty()
    }
    fun escolher(codigo: String, turma: String?) {
        val atual = s ?: return
        val novo = escolhas.toMutableMap().apply { if (turma == null) remove(codigo) else put(codigo, turma) }
        escopo.launch { banco.ofertas().salvar(atual.comEscolhas(novo)) }
    }
    var comparar by remember { mutableStateOf(false) }
    if (comparar && s != null) DialogoComparar(itens, s) { comparar = false }
    // Matérias escolhidas com a turma e os horários dela.
    val escolhidas = itens.mapNotNull { i -> escolhas[i.disciplina.codigo]?.let { t -> i.disciplina.turmas.firstOrNull { it.turma == t }?.let { i to it } } }
    val conflitos = Planejador.conflitos(escolhidas.associate { (i, t) -> i.nome to t.blocos })
    val corDe = escolhidas.mapIndexed { n, (i, _) -> i.disciplina.codigo to CORES_GRADE[n % CORES_GRADE.size] }.toMap()

    LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Horário ideal", oferta?.let { "Oferta ${it.semestre ?: ""} · ${plural(it.disciplinas.size, "disciplina")}" }) }
        if (oferta == null) {
            item {
                CardApp {
                    EstadoVazio(Icons.Outlined.UploadFile, "Importe o PDF \"Oferta de Disciplinas por Curso\" do Portal do Aluno para ver as turmas, horários e vagas do próximo semestre.") {
                        Button(onClick = { importar.launch(arrayOf("application/pdf")) }) { Text("Importar PDF da oferta") }
                    }
                }
            }
            item { Folga() }
            return@LazyColumn
        }

        // Semestre atual: chance de passar em cada matéria em curso.
        if (sit.chances.isNotEmpty()) item {
            CardApp {
                Text("Semestre atual", style = MaterialTheme.typography.titleMedium)
                sit.chances.entries.sortedBy { it.key }.forEach { (nome, c) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Etiqueta(c.rotulo, corChance(c))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Contar chance alta como aprovada", style = MaterialTheme.typography.bodyMedium)
                        Text("Precisa de menos de 3 no que falta: quase garantido. Menos de 5: chance alta.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(contarProvaveis, { contarProvaveis = it })
                }
            }
        }

        // Duas montagens para comparar.
        val sv = s ?: return@LazyColumn
        item { Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    listOf(false to "Montagem A", true to "Montagem B").forEachIndexed { i, (b, rotulo) ->
                        SegmentedButton(sv.usandoB == b, { escopo.launch { banco.ofertas().salvar(sv.copy(usandoB = b)) } }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(rotulo) }
                    }
                }
                TextButton(onClick = { comparar = true }) { Text("Comparar") }
            }
            if (escolhas.isEmpty() && sv.turmas(!sv.usandoB).isNotEmpty()) TextButton(onClick = {
                escopo.launch { banco.ofertas().salvar(sv.comEscolhas(sv.turmas(!sv.usandoB))) }
            }) { Text("Começar copiando a montagem ${if (sv.usandoB) "A" else "B"}") }
        } }

        // Resumo e calendário da semana.
        item {
            CardApp {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NumeroGrande("${escolhidas.size}", if (escolhidas.size == 1) "matéria" else "matérias", modifier = Modifier.weight(1f))
                    NumeroGrande("${escolhidas.sumOf { it.first.creditos ?: 0 }}", "créditos", modifier = Modifier.weight(1f))
                    NumeroGrande("${escolhidas.sumOf { it.first.disciplina.cargaHoraria }} h", "carga", modifier = Modifier.weight(1f))
                }
                if (escolhidas.any { it.first.creditos == null }) Text("Matérias fora da matriz do app não somam créditos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                conflitos.forEach { (a, b) -> Etiqueta("Choque: $a × $b", Etiquetas.vermelho) }
                escolhidas.flatMap { (i, _) -> i.coPendentes.filter { co -> escolhidas.none { it.first.nome == co } }.map { i.nome to it } }
                    .forEach { (a, co) -> Text("$a tem co-requisito $co: curse junto ou antes.", style = MaterialTheme.typography.bodySmall, color = Etiquetas.amarelo) }
                if (escolhidas.isEmpty()) EstadoVazio(Icons.Outlined.CalendarMonth, "Toque numa turma abaixo para colocá-la na grade.")
                else CalendarioSemana(escolhidas.flatMap { (i, t) -> t.blocos.map { Triple(i.nome, it, corDe.getValue(i.disciplina.codigo)) } }, conflitos.flatMap { listOf(it.first, it.second) }.toSet())
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Seu próximo período: ${periodo}º", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    IconButton({ if (periodo > 1) periodo-- }) { Icon(Icons.Outlined.Remove, "Período anterior") }
                    IconButton({ if (periodo < 10) periodo++ }) { Icon(Icons.Outlined.Add, "Próximo período") }
                }
            }
        }

        // Uma pasta por tipo (obrigatória/optativa) e situação; as já cursadas ficam recolhidas no fim da página.
        val ordem = listOf(Matricula.Status.LIBERADA, Matricula.Status.SE_PASSAR, Matricula.Status.SEM_REGRAS, Matricula.Status.TRAVADA, Matricula.Status.CURSANDO)
        val ordenar = compareBy<Matricula.Item>({ it.disciplina.periodo != periodo }, { it.disciplina.periodo ?: 99 }, { it.nome })
        fun pasta(tipo: String, status: Matricula.Status, lista: List<Matricula.Item>) {
            if (lista.isEmpty()) return
            val chave = "$tipo-${status.name}"
            val aberta = chave in abertas
            item(key = chave) {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { abertas = if (aberta) abertas - chave else abertas + chave }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (aberta) Icons.Outlined.FolderOpen else Icons.Outlined.Folder, null, tint = corStatus(status))
                    Text("  " + (if (status == Matricula.Status.FEITA) (if (tipo == "P") "Optativas" else "Obrigatórias") else status.rotulo), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    val escolhidasAqui = lista.count { it.disciplina.codigo in escolhas }
                    Text(listOfNotNull("${lista.size}", if (escolhidasAqui > 0) "$escolhidasAqui na grade" else null).joinToString(" · "),
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(if (aberta) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (aberta) "Recolher" else "Abrir")
                }
            }
            if (aberta) items(lista.sortedWith(ordenar), key = { "$chave-${it.disciplina.codigo}" }) { i ->
                CardOferta(i, escolhas[i.disciplina.codigo], sit.chances, corDe[i.disciplina.codigo], destaque = i.disciplina.periodo == periodo,
                    recolhida = i.disciplina.codigo in recolhidas, alternar = { alternarRecolhida(i.disciplina.codigo) }) { escolher(i.disciplina.codigo, it) }
            }
        }
        listOf("O" to "Obrigatórias", "P" to "Optativas").forEach { (tipo, titulo) ->
            val doTipo = itens.filter { it.disciplina.optativa == (tipo == "P") }
            if (doTipo.any { it.status != Matricula.Status.FEITA }) item { TituloSecao(titulo) }
            ordem.forEach { st -> pasta(tipo, st, doTipo.filter { it.status == st }) }
        }
        if (itens.any { it.status == Matricula.Status.FEITA }) item { TituloSecao("Já cursadas") }
        listOf("O" to "Obrigatórias", "P" to "Optativas").forEach { (tipo, _) ->
            pasta(tipo, Matricula.Status.FEITA, itens.filter { it.disciplina.optativa == (tipo == "P") && it.status == Matricula.Status.FEITA })
        }
        item {
            Column {
            TextButton(onClick = { importar.launch(arrayOf("application/pdf")) }) { Icon(Icons.Outlined.UploadFile, null); Text("  Importar outra oferta") }
            Text("Vagas e horários como no PDF da oferta. Pré-requisitos pela matriz do curso (PPC ${CatalogoCurso.atual.ppc}).",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Folga() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardOferta(
    i: Matricula.Item, escolhida: String?, chances: Map<String, Chance>, cor: Color?, destaque: Boolean,
    recolhida: Boolean, alternar: () -> Unit, escolher: (String?) -> Unit,
) {
    val d = i.disciplina
    if (recolhida) {
        // Card pequeno: só o nome e a situação; toque para abrir de novo.
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClick = alternar).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(i.nome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (escolhida != null) Etiqueta("Turma $escolhida", cor ?: MaterialTheme.colorScheme.primary)
            Icon(Icons.Outlined.ExpandMore, "Abrir ${i.nome}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    CardApp(if (destaque) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), MaterialTheme.shapes.large) else Modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Text(i.nome, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2)
            IconButton(alternar, Modifier.size(32.dp)) { Icon(Icons.Outlined.ExpandLess, "Recolher ${i.nome}") }
        }
        Text(
            listOfNotNull(d.codigo, d.periodo?.let { "${it}º período" } ?: "optativa", "${d.cargaHoraria} h", i.creditos?.let { plural(it, "crédito") }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Etiqueta(i.status.rotulo, corStatus(i.status))
            if (destaque) Etiqueta("Seu período", MaterialTheme.colorScheme.primary)
        }
        if (i.dependeDe.isNotEmpty()) Text(
            "Depende de passar em " + i.dependeDe.joinToString(", ") { n -> chances[n]?.let { "$n (${it.rotulo.lowercase()})" } ?: n },
            style = MaterialTheme.typography.bodySmall, color = Etiquetas.azul,
        )
        if (i.faltam.isNotEmpty()) Text("Falta: " + i.faltam.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Etiquetas.vermelho)
        if (i.coPendentes.isNotEmpty()) Text("Co-requisito: " + i.coPendentes.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Etiquetas.amarelo)
        d.turmas.forEach { t ->
            val sel = t.turma == escolhida
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                    .background(if (sel) (cor ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { escolher(if (sel) null else t.turma) }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(sel, { escolher(if (sel) null else t.turma) })
                Column(Modifier.weight(1f)) {
                    Text("Turma ${t.turma} · " + (t.blocos.joinToString(", ") { textoBloco(it) }.ifEmpty { "sem horário no PDF" }), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOfNotNull(t.docente.takeIf { it.isNotBlank() }, "${plural(t.disponiveis, "vaga")} de ${t.ofertadas}").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = if (t.disponiveis == 0) Etiquetas.vermelho else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val DIAS_CURTOS = mapOf(DayOfWeek.MONDAY to "Seg", DayOfWeek.TUESDAY to "Ter", DayOfWeek.WEDNESDAY to "Qua", DayOfWeek.THURSDAY to "Qui",
    DayOfWeek.FRIDAY to "Sex", DayOfWeek.SATURDAY to "Sáb", DayOfWeek.SUNDAY to "Dom")

private fun textoBloco(b: Planejador.Bloco) = "${DIAS_CURTOS[b.dia]} ${hora(b.inicio)}–${hora(b.fim)}"

/** Grade da semana proporcional ao horário: um bloco por aula, com a cor da matéria. Só para visualizar. */
@Composable
private fun CalendarioSemana(aulas: List<Triple<String, Planejador.Bloco, Color>>, emChoque: Set<String>) {
    val dias = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY) + aulas.map { it.second.dia }.filter { it >= DayOfWeek.SATURDAY }.distinct().sorted()
    val inicio = aulas.minOf { it.second.inicio.hour }
    val fim = aulas.maxOf { it.second.fim.let { f -> if (f.minute > 0) f.hour + 1 else f.hour } }
    val porHora = 44.dp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.width(36.dp))
        dias.forEach { Text(DIAS_CURTOS.getValue(it), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.width(36.dp).height(porHora * (fim - inicio))) {
            (inicio until fim).forEach { h ->
                Text("%02d".format(h), Modifier.offset(y = porHora * (h - inicio)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        dias.forEach { dia ->
            Box(Modifier.weight(1f).height(porHora * (fim - inicio)).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f))) {
                aulas.filter { it.second.dia == dia }.forEach { (nome, b, cor) ->
                    val topo = (b.inicio.hour - inicio) + b.inicio.minute / 60f
                    val altura = (b.fim.toSecondOfDay() - b.inicio.toSecondOfDay()) / 3600f
                    Box(
                        Modifier.offset(y = porHora * topo).fillMaxWidth().height(porHora * altura).padding(1.dp).clip(MaterialTheme.shapes.small)
                            .background(cor.copy(alpha = 0.25f))
                            .let { if (nome in emChoque) it.border(2.dp, Etiquetas.vermelho, MaterialTheme.shapes.small) else it }.padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(abreviarNome(nome), style = MaterialTheme.typography.labelSmall, color = cor, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 4)
                    }
                }
            }
        }
    }
}

/** Nome curto para a grade: "Circuitos Elétricos II" vira "Circ. Elét. II". */
internal fun abreviarNome(nome: String) = nome.split(' ').filter { it.length > 2 || it.uppercase() == it }
    .joinToString(" ") { if (it.length > 6 && it.uppercase() != it) it.take(4) + "." else it }

/** Obrigatórias da matriz por período, com situação e pré-requisitos (PPC 2022). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelaObrigatorias(banco: BancoApp) {
    val sit = situacaoAtual(banco)
    val salva by banco.ofertas().ultima().collectAsState(initial = null)
    val naOferta = remember(salva?.dados) { salva?.oferta?.disciplinas?.map { it.codigo }?.toSet().orEmpty() }
    var filtro by rememberSaveable { mutableStateOf("TODAS") }
    // Períodos recolhidos (guardados no aparelho); todos começam abertos.
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("matricula", android.content.Context.MODE_PRIVATE) }
    var fechados by remember { mutableStateOf(prefs.getStringSet("obrig_periodos_recolhidos", emptySet())!!.toSet()) }
    fun alternarPeriodo(chave: String) {
        fechados = if (chave in fechados) fechados - chave else fechados + chave
        prefs.edit().putStringSet("obrig_periodos_recolhidos", fechados).apply()
    }
    val obrig = CatalogoCurso.itens.filter { !it.optativa }
    val acesso = obrig.associateWith { CatalogoCurso.acesso(it, sit.concluidas, sit.cursando) }
    val visiveis = obrig.filter { o ->
        when (filtro) {
            "PODE" -> o.nome !in sit.concluidas && o.nome !in sit.cursando && acesso.getValue(o).first == CatalogoCurso.Acesso.PODE
            "FALTAM" -> o.nome !in sit.concluidas
            "FEITAS" -> o.nome in sit.concluidas
            else -> true
        }
    }
    LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TituloTela("Obrigatórias", "${obrig.count { it.nome in sit.concluidas }} de ${obrig.size} cursadas · PPC ${CatalogoCurso.atual.ppc}") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("TODAS" to "Todas", "PODE" to "Pode fazer", "FALTAM" to "Faltam", "FEITAS" to "Já cursei").forEach { (k, r) -> FilterChip(filtro == k, { filtro = k }, { Text(r) }) }
            }
        }
        visiveis.groupBy { it.periodo }.toSortedMap(compareBy { it ?: 99 }).forEach { (per, lista) ->
            val chave = per.toString()
            val aberto = chave !in fechados
            item(key = "per-$chave") {
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { alternarPeriodo(chave) }, verticalAlignment = Alignment.CenterVertically) {
                    TituloSecao("${per}º período · ${lista.count { it.nome in sit.concluidas }}/${obrig.count { it.periodo == per }}") {
                        Icon(if (aberto) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (aberto) "Recolher ${per}º período" else "Abrir ${per}º período")
                    }
                }
            }
            if (aberto) items(lista, key = { it.nome }) { o ->
                val (a, faltam) = acesso.getValue(o)
                CardApp {
                    Text(o.nome, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text("${o.codigo} · ${plural(o.creditos, "crédito")} · ${o.cargaHoraria} h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val chance = sit.chances[o.nome]
                        when {
                            o.nome in sit.concluidas -> Etiqueta("Cursada", Etiquetas.verde)
                            o.nome in sit.cursando -> Etiqueta("Cursando" + (chance?.let { " · ${it.rotulo.lowercase()}" } ?: ""), chance?.let(::corChance) ?: Etiquetas.amarelo)
                            a == CatalogoCurso.Acesso.PODE -> Etiqueta("Pode fazer", Etiquetas.verde)
                            a == CatalogoCurso.Acesso.APOS_SEMESTRE -> Etiqueta("Próximo período", Etiquetas.azul)
                            else -> Etiqueta("Travada", Etiquetas.vermelho)
                        }
                        if (o.codigo in naOferta && o.nome !in sit.concluidas) Etiqueta("Na oferta ${salva?.semestre ?: ""}", MaterialTheme.colorScheme.primary)
                    }
                    if (o.preRequisitos.isNotEmpty()) Text(
                        "Pré-requisitos: " + o.preRequisitos.joinToString(", ") { if (it in sit.concluidas) "$it ✓" else it },
                        style = MaterialTheme.typography.bodySmall, color = if (faltam.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Etiquetas.vermelho,
                    )
                    if (o.coRequisitos.isNotEmpty()) Text("Co-requisito (antes ou junto): " + o.coRequisitos.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    br.ufes.appufes.ui.AlgoErrado("${o.nome} (${o.codigo ?: "sem código"})")
                }
            }
        }
        item { Folga() }
    }
}

/** Resumo de uma montagem: matérias escolhidas com a turma, créditos, horas e choques. */
private fun resumoMontagem(itens: List<Matricula.Item>, escolhas: Map<String, String>): Triple<List<Pair<Matricula.Item, LeitorOferta.Turma>>, List<Pair<String, String>>, Set<java.time.DayOfWeek>> {
    val escolhidas = itens.mapNotNull { i -> escolhas[i.disciplina.codigo]?.let { t -> i.disciplina.turmas.firstOrNull { it.turma == t }?.let { i to it } } }
    val conflitos = Planejador.conflitos(escolhidas.associate { (i, t) -> i.nome to t.blocos })
    return Triple(escolhidas, conflitos, escolhidas.flatMap { it.second.blocos.map { b -> b.dia } }.toSet())
}

@Composable
private fun DialogoComparar(itens: List<Matricula.Item>, s: br.ufes.appufes.data.OfertaSalva, fechar: () -> Unit) {
    val lados = listOf("A" to resumoMontagem(itens, s.turmas(false)), "B" to resumoMontagem(itens, s.turmas(true)))
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Comparar montagens") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    lados.forEach { (nome, r) ->
                        val (esc, conf, dias) = r
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Montagem $nome", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text("${plural(esc.size, "matéria")} · ${esc.sumOf { it.first.creditos ?: 0 }} cr", style = MaterialTheme.typography.bodyMedium)
                            Text("${esc.sumOf { it.first.disciplina.cargaHoraria }} h · ${plural(dias.size, "dia")} com aula", style = MaterialTheme.typography.bodySmall)
                            Text(if (conf.isEmpty()) "Sem choque" else plural(conf.size, "choque"), style = MaterialTheme.typography.bodySmall,
                                color = if (conf.isEmpty()) Etiquetas.verde else Etiquetas.vermelho)
                            Text("${esc.count { it.first.status == Matricula.Status.LIBERADA }} liberadas · ${esc.count { it.first.status == Matricula.Status.SE_PASSAR }} dependem do semestre atual",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val a = lados[0].second.first.map { it.first.nome }.toSet()
                val b = lados[1].second.first.map { it.first.nome }.toSet()
                if ((a - b).isNotEmpty()) Text("Só na A: " + (a - b).sorted().joinToString(", "), style = MaterialTheme.typography.bodySmall)
                if ((b - a).isNotEmpty()) Text("Só na B: " + (b - a).sorted().joinToString(", "), style = MaterialTheme.typography.bodySmall)
                if ((a intersect b).isNotEmpty()) Text("Nas duas: " + (a intersect b).sorted().joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = fechar) { Text("Fechar") } },
    )
}

/** Simulação dos semestres até a formatura (PPC 2022), com o limite de horas por semestre ajustável. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelaFormatura(banco: BancoApp) {
    val ctx = LocalContext.current
    val sit = situacaoAtual(banco)
    val semestre by banco.semestres().atual().collectAsState(initial = null)
    val atividades by banco.extras().atividades().collectAsState(initial = emptyList())
    val prefs = remember { ctx.getSharedPreferences("matricula", android.content.Context.MODE_PRIVATE) }
    var maxHoras by remember { mutableIntStateOf(prefs.getInt("max_horas", 450)) }
    fun mudarMax(v: Int) { maxHoras = v.coerceIn(240, 600); prefs.edit().putInt("max_horas", maxHoras).apply() }
    val r = remember(sit, semestre?.nome, maxHoras) { PlanoFormatura.simular(sit.concluidas, sit.cursando, semestre?.nome, maxHoras) }
    val complementares = atividades.sumOf { it.horas }
    val faltamObrig = CatalogoCurso.itens.count { !it.optativa && it.nome !in sit.concluidas && it.nome !in sit.cursando }

    LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 900.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TituloTela("Até a formatura", "Simulação pelo PPC ${CatalogoCurso.atual.ppc} e pelo que você já fez") }
        item {
            CardApp {
                Text("Formatura prevista", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r.formatura ?: "não deu para prever", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NumeroGrande("${r.semestres.size}", if (r.semestres.size == 1) "semestre" else "semestres", modifier = Modifier.weight(1f))
                    NumeroGrande("$faltamObrig", "obrigatórias", modifier = Modifier.weight(1f))
                    NumeroGrande("${(PlanoFormatura.HORAS_OPTATIVAS - r.horasOptativasFeitas).coerceAtLeast(0)} h", "optativas", modifier = Modifier.weight(1f))
                }
                val faltaCompl = (PlanoFormatura.HORAS_COMPLEMENTARES - complementares).coerceAtLeast(0)
                Text(if (faltaCompl == 0) "Horas complementares completas ($complementares h)." else "Faltam $faltaCompl h de atividades complementares (aba Curso).",
                    style = MaterialTheme.typography.bodySmall, color = if (faltaCompl == 0) Etiquetas.verde else Etiquetas.amarelo)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Até $maxHoras h por semestre", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    IconButton({ mudarMax(maxHoras - 30) }) { Icon(Icons.Outlined.Remove, "Menos horas") }
                    IconButton({ mudarMax(maxHoras + 30) }) { Icon(Icons.Outlined.Add, "Mais horas") }
                }
                Text("Supõe que você passa no que está cursando e que toda matéria é oferecida todo semestre. O PPC pede ${PlanoFormatura.HORAS_OPTATIVAS} h de optativas, ${PlanoFormatura.HORAS_COMPLEMENTARES} h de atividades complementares" + CatalogoCurso.atual.let { c -> if (c.semestresMax > 0) " e de ${c.semestresMin} a ${c.semestresMax} semestres." else "." },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (r.semLugar.isNotEmpty()) item {
            CardApp { Text("Não couberam: " + r.semLugar.joinToString(", ") { it.nome }, color = Etiquetas.vermelho, style = MaterialTheme.typography.bodySmall) }
        }
        r.semestres.forEach { sem ->
            item(key = sem.nome) {
                CardApp {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sem.nome, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Text("${sem.horas} h · ${sem.creditos} cr", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    sem.obrigatorias.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.nome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            m.periodo?.let { Etiqueta("${it}º", Etiquetas.azul) }
                        }
                    }
                    if (sem.horasOptativas > 0) Text("+ ${sem.horasOptativas} h de optativas (${sem.horasOptativas / PlanoFormatura.HORAS_OPTATIVA_TIPICA} de 60 h)",
                        style = MaterialTheme.typography.bodyMedium, color = Etiquetas.roxo)
                }
            }
        }
        item { Folga() }
    }
}
