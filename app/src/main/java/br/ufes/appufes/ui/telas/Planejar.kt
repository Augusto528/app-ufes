package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.data.AvaliacaoDao
import br.ufes.appufes.data.CategoriaDao
import br.ufes.appufes.data.Concluida
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.ExtrasDao
import br.ufes.appufes.data.HistoricoDao
import br.ufes.appufes.data.Oferta
import br.ufes.appufes.data.OfertaDao
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.CatalogoCurso.Acesso
import br.ufes.appufes.dominio.Chance
import br.ufes.appufes.dominio.LeitorOferta
import br.ufes.appufes.dominio.Matricula
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.Planejador
import br.ufes.appufes.dominio.PlanoFormatura
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.DayOfWeek
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** O que a aba Planejar usa do banco, igual no celular e no PC, e o que cada um faz do seu jeito. */
class DadosPlanejar(
    private val semestres: SemestreDao, private val disciplinas: DisciplinaDao, private val avaliacoes: AvaliacaoDao, private val categorias: CategoriaDao,
    private val historico: HistoricoDao, private val ofertas: OfertaDao, private val extras: ExtrasDao,
    /** Preferências do aparelho (pastas abertas, horas por semestre). */
    val guarda: Guarda,
    /** Escolher o PDF da oferta e salvar. */
    val importarOferta: () -> Unit,
    /** Link para avisar de um erro na matriz; nulo esconde. */
    val algoErrado: (@Composable (String) -> Unit)? = null,
) {
    fun semestres() = semestres
    fun disciplinas() = disciplinas
    fun avaliacoes() = avaliacoes
    fun categorias() = categorias
    fun historico() = historico
    fun ofertas() = ofertas
    fun extras() = extras
}

/** Preferências simples do aparelho. */
interface Guarda {
    fun lista(chave: String): Set<String>
    fun guardar(chave: String, valor: Set<String>)
    fun numero(chave: String, padrao: Int): Int
    fun guardar(chave: String, valor: Int)
}

/** Aba Planejar: horário do próximo semestre pela oferta, simulação até a formatura, obrigatórias e optativas. */
@Composable
fun TelaPlanejar(banco: DadosPlanejar) {
    var aba by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Segmentos(listOf("Horário", "Formatura", "Obrigatórias", "Optativas"), aba, Modifier.widthIn(max = LARGURA).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) { aba = it }
        when (aba) {
            0 -> MontarHorario(banco)
            1 -> TelaFormatura(banco)
            2 -> TelaObrigatorias(banco)
            else -> TelaOptativas(banco)
        }
    }
}

private val LARGURA = 1040.dp

@Composable
private fun Lista(conteudo: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().wrapContentWidth().widthIn(max = LARGURA).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = conteudo,
)

/** O que você já fez, o que está cursando e a chance de passar em cada matéria em curso (nomes da matriz). */
private data class SituacaoAtual(val concluidas: Set<String>, val cursando: Set<String>, val chances: Map<String, Chance>, val semestres: Int) {
    val provaveis get() = chances.filterValues { it.provavel }.keys
}

@Composable
private fun situacaoAtual(banco: DadosPlanejar): SituacaoAtual {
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

private val CORES_GRADE get() = Etiquetas.materias

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MontarHorario(banco: DadosPlanejar) {
    val escopo = rememberCoroutineScope()
    val salva by banco.ofertas().ultima().collectAsState(initial = null)
    val sit = situacaoAtual(banco)
    var contarProvaveis by rememberSaveable { mutableStateOf(true) }
    var periodo by rememberSaveable(sit.semestres) { mutableIntStateOf((sit.semestres + 1).coerceIn(1, 10)) }
    // Pastas abertas: "O-LIBERADA", "P-FEITA"... (O = obrigatórias, P = optativas). Liberadas começam abertas.
    // Matérias recolhidas em card pequeno (guardadas no aparelho).
    var recolhidas by remember { mutableStateOf(banco.guarda.lista("recolhidas")) }
    fun alternarRecolhida(codigo: String) {
        recolhidas = if (codigo in recolhidas) recolhidas - codigo else recolhidas + codigo
        banco.guarda.guardar("recolhidas", recolhidas)
    }
    var abertas by rememberSaveable { mutableStateOf(setOf("O-LIBERADA", "P-LIBERADA")) }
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

    Lista {
        item { TituloTela("Horário ideal", oferta?.let { "Oferta ${it.semestre ?: ""} · ${plural(it.disciplinas.size, "disciplina")}" }) }
        if (oferta == null) {
            item {
                CardApp {
                    EstadoVazio(Icons.Outlined.UploadFile, "Importe o PDF \"Oferta de Disciplinas por Curso\" do Portal do Aluno para ver as turmas, horários e vagas do próximo semestre.") {
                        Button(onClick = { banco.importarOferta() }) { Text("Importar PDF da oferta") }
                    }
                }
            }
            item { Folga() }
            return@Lista
        }

        // Semestre atual: chance de passar em cada matéria em curso.
        if (sit.chances.isNotEmpty()) item {
            val altas = sit.provaveis.size
            Secao("Semestre atual", if (altas == 0) "${plural(sit.chances.size, "matéria")} em curso" else "${plural(altas, "matéria")} com chance alta" + when {
                !contarProvaveis -> ""
                altas == 1 -> ", contando como aprovada"
                else -> ", contando como aprovadas"
            }) {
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
        val sv = s ?: return@Lista
        item { Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Segmentos(listOf("Montagem A", "Montagem B"), if (sv.usandoB) 1 else 0, Modifier.weight(1f)) { escopo.launch { banco.ofertas().salvar(sv.copy(usandoB = it == 1)) } }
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Seu próximo período: ${periodo}º", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    BotaoIcone(Icons.Outlined.Remove, "Período anterior", fundo = MaterialTheme.colorScheme.surfaceContainerHighest) { if (periodo > 1) periodo-- }
                    BotaoIcone(Icons.Outlined.Add, "Próximo período", fundo = MaterialTheme.colorScheme.surfaceContainerHighest) { if (periodo < 10) periodo++ }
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
            TextButton(onClick = { banco.importarOferta() }) { Icon(Icons.Outlined.UploadFile, null); Text("  Importar outra oferta") }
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

/** Obrigatórias da matriz: quanto já foi e uma seção por período, com a situação e os pré-requisitos de cada matéria. */
@Composable
private fun TelaObrigatorias(banco: DadosPlanejar) {
    val sit = situacaoAtual(banco)
    val salva by banco.ofertas().ultima().collectAsState(initial = null)
    val naOferta = remember(salva?.dados) { salva?.oferta?.disciplinas?.map { it.codigo }?.toSet().orEmpty() }
    var filtro by rememberSaveable { mutableStateOf("TODAS") }
    // Períodos abertos, guardados no aparelho; antes da primeira escolha, só os que têm matéria em curso. Com "Pode fazer" e "Faltam" todos começam abertos, para a resposta já aparecer.
    var escolhidos by remember { mutableStateOf(banco.guarda.lista("obrig_periodos_abertos").ifEmpty { null }) }
    var fechadosNoFiltro by remember(filtro) { mutableStateOf(emptySet<String>()) }
    val filtroAbre = filtro == "PODE" || filtro == "FALTAM"
    val obrig = CatalogoCurso.itens.filter { !it.optativa }
    val acesso = obrig.associateWith { CatalogoCurso.acesso(it, sit.concluidas, sit.cursando) }
    fun entra(o: CatalogoCurso.Item, filtro: String) = when (filtro) {
        "PODE" -> o.nome !in sit.concluidas && o.nome !in sit.cursando && acesso.getValue(o).first == CatalogoCurso.Acesso.PODE
        "FALTAM" -> o.nome !in sit.concluidas
        "FEITAS" -> o.nome in sit.concluidas
        else -> true
    }
    val abertos = escolhidos ?: obrig.filter { it.nome in sit.cursando && it.nome !in sit.concluidas }.map { it.periodo.toString() }.toSet()
    val feitas = obrig.count { it.nome in sit.concluidas }
    val cursando = obrig.count { it.nome in sit.cursando && it.nome !in sit.concluidas }
    BoxWithConstraints {
        val colunas = colunasDeCards(maxWidth)
        Lista {
            item { CabecalhoTela("Obrigatórias", "PPC ${CatalogoCurso.atual.ppc}") }
            item { Andamento("Cursadas", "$feitas", "de ${obrig.size} obrigatórias · $cursando cursando agora", feitas.toFloat() / obrig.size.coerceAtLeast(1), cursando.toFloat() / obrig.size.coerceAtLeast(1), "Cursadas") }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("TODAS" to "Todas", "PODE" to "Pode fazer", "FALTAM" to "Faltam", "FEITAS" to "Já cursei").forEach { (k, r) -> ChipContagem(filtro == k, r, obrig.count { entra(it, k) }) { filtro = k } }
                }
            }
            obrig.filter { entra(it, filtro) }.groupBy { it.periodo }.toSortedMap(compareBy { it ?: 99 }).forEach { (per, lista) ->
                val chave = per.toString()
                val doPeriodo = obrig.filter { it.periodo == per }
                val emCurso = doPeriodo.count { it.nome in sit.cursando && it.nome !in sit.concluidas }
                item(key = "per-$chave") {
                    Secao(
                        "${per}º período", "${doPeriodo.count { it.nome in sit.concluidas }} de ${doPeriodo.size} cursadas" + if (emCurso > 0) " · $emCurso cursando" else "",
                        aberta = if (filtroAbre) chave !in fechadosNoFiltro else chave in abertos,
                        alternar = {
                            if (filtroAbre) fechadosNoFiltro = if (chave in fechadosNoFiltro) fechadosNoFiltro - chave else fechadosNoFiltro + chave
                            else {
                                // "escolhido" separa "fechou todos" de "ainda não mexeu".
                                val novos = (if (chave in abertos) abertos - chave else abertos + chave) + "escolhido"
                                escolhidos = novos
                                banco.guarda.guardar("obrig_periodos_abertos", novos)
                            }
                        },
                    ) {
                        lista.chunked(colunas).forEach { linha ->
                            LinhaDeCards(linha, colunas, MaterialTheme.colorScheme.surfaceContainerHigh) { o ->
                                CardMatriz(o, sit, acesso.getValue(o).first, banco.algoErrado,
                                    extra = if (o.codigo in naOferta && o.nome !in sit.concluidas) ({ Etiqueta("Na oferta ${salva?.semestre ?: ""}".trim(), Etiquetas.roxo) }) else null)
                            }
                        }
                    }
                }
            }
            item { Folga() }
        }
    }
}

private fun colunasDeCards(largura: Dp) = (minOf(largura, LARGURA) / 300.dp).toInt().coerceIn(1, 3)

/** Cards lado a lado com a mesma altura: o fundo é medido depois do conteúdo, para nada ficar cortado. */
@Composable
private fun LinhaDeCards(linha: List<CatalogoCurso.Item>, colunas: Int, fundo: Color, card: @Composable (CatalogoCurso.Item) -> Unit) {
    Layout({
        linha.forEach { Box { card(it) } }
        linha.forEach { Box(Modifier.background(fundo, RoundedCornerShape(14.dp))) }
    }) { itens, limites ->
        val vao = 10.dp.roundToPx()
        val largura = (limites.maxWidth - vao * (colunas - 1)) / colunas
        val cards = itens.take(linha.size).map { it.measure(Constraints.fixedWidth(largura)) }
        val altura = cards.maxOf { it.height }
        val fundos = itens.drop(linha.size).map { it.measure(Constraints.fixed(largura, altura)) }
        layout(limites.maxWidth, altura) {
            fundos.forEachIndexed { i, f -> f.placeRelative(i * (largura + vao), 0) }
            cards.forEachIndexed { i, c -> c.placeRelative(i * (largura + vao), 0) }
        }
    }
}

/** Filtro com a quantidade ao lado do nome. */
@Composable
private fun ChipContagem(escolhido: Boolean, texto: String, n: Int, cor: Color? = null, clique: () -> Unit) = ChipApp(escolhido, clique, {
    Text(buildAnnotatedString {
        cor?.let { withStyle(SpanStyle(color = it)) { append("● ") } }
        append(texto)
        withStyle(SpanStyle(fontSize = 11.sp, color = LocalContentColor.current.copy(alpha = 0.65f))) { append("  $n") }
    })
})

/** Matéria da matriz: situação, etiquetas e cada pré-requisito na cor de quem já fez, está cursando ou ainda falta. */
@Composable
private fun CardMatriz(
    o: CatalogoCurso.Item, sit: SituacaoAtual, acesso: CatalogoCurso.Acesso, algoErrado: (@Composable (String) -> Unit)?,
    extra: (@Composable () -> Unit)? = null, marcada: Boolean = false, marcar: ((Boolean) -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val feita = o.nome in sit.concluidas
    val emCurso = o.nome in sit.cursando
    Column(
        Modifier.fillMaxWidth().alpha(if (feita) 0.7f else if (!emCurso && acesso == CatalogoCurso.Acesso.TRAVADO) 0.85f else 1f).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Column {
            Text(o.nome, style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
            Text(listOfNotNull(o.codigo, plural(o.creditos, "crédito"), "${o.cargaHoraria} h").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (o.optativa) {
                if (o.siglasLinhas.isEmpty()) Etiqueta("Sem linha de formação", Color.Gray)
                o.siglasLinhas.forEach { Etiqueta(CatalogoCurso.LINHAS[it] ?: it, corDaLinha(it)) }
            }
            val chance = sit.chances[o.nome]
            when {
                feita -> Etiqueta("Cursada", Etiquetas.verde)
                emCurso -> Etiqueta("Cursando" + (chance?.takeIf { it != Chance.SEM_NOTAS }?.let { " · ${it.rotulo.lowercase()}" } ?: ""), chance?.takeIf { it != Chance.SEM_NOTAS }?.let(::corChance) ?: Etiquetas.amarelo)
                acesso == CatalogoCurso.Acesso.PODE -> Etiqueta("Pode fazer", Etiquetas.verde)
                acesso == CatalogoCurso.Acesso.APOS_SEMESTRE -> Etiqueta("Próximo período", Etiquetas.azul)
                else -> Etiqueta("Travada", Etiquetas.vermelho)
            }
            extra?.invoke()
        }
        Text(buildAnnotatedString {
            append(when (o.preRequisitos.size) { 0 -> "Sem pré-requisito"; 1 -> "Pré-requisito: "; else -> "Pré-requisitos: " })
            o.preRequisitos.forEachIndexed { i, p ->
                if (i > 0) append(", ")
                val (texto, cor) = when (p) { in sit.concluidas -> "$p ✓" to Etiquetas.verde; in sit.cursando -> "$p (cursando)" to Etiquetas.amarelo; else -> p to Etiquetas.vermelho }
                withStyle(SpanStyle(color = cor)) { append(texto) }
            }
        }, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        if (o.coRequisitos.isNotEmpty()) Text("Co-requisito (antes ou junto): " + o.coRequisitos.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        if (marcar != null || algoErrado != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (marcar != null) Row(
                    Modifier.clip(MaterialTheme.shapes.small).toggleable(marcada, role = Role.Checkbox, onValueChange = marcar).padding(vertical = 6.dp).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(if (marcada) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank, null, Modifier.size(20.dp), tint = if (marcada) c.primary else c.onSurfaceVariant)
                    Text("Já cursei", style = MaterialTheme.typography.bodySmall)
                }
            }
            algoErrado?.invoke("${o.nome} (${o.codigo ?: "sem código"})")
        }
    }
}

/**
 * Optativas da matriz (planilha Optativas): linha de formação, o que você já cursou e se os pré-requisitos estão cumpridos.
 * Concluídas = aprovadas no app (inclui as notas da planilha Controle) + marcadas "Já cursei".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelaOptativas(banco: DadosPlanejar) {
    val escopo = rememberCoroutineScope()
    val marcadas by banco.historico().concluidas().collectAsState(initial = emptyList())
    var linha by rememberSaveable { mutableStateOf<String?>(null) }
    var filtro by rememberSaveable { mutableStateOf("TODAS") }
    var ordem by rememberSaveable { mutableStateOf("AZ") }
    var busca by rememberSaveable { mutableStateOf("") }
    var menuOrdem by remember { mutableStateOf(false) }

    val sit = situacaoAtual(banco)
    val concluidas = sit.concluidas
    val cursando = sit.cursando

    val optativas = CatalogoCurso.itens.filter { it.optativa }
    val info = optativas.associateWith { CatalogoCurso.acesso(it, concluidas, cursando) }
    fun situacao(o: CatalogoCurso.Item) = when {
        o.nome in concluidas -> 4
        o.nome in cursando -> 3
        else -> info.getValue(o).first.ordinal // PODE 0, APOS_SEMESTRE 1, TRAVADO 2
    }
    val termo = busca.trim().lowercase()
    val visiveis = optativas.filter { o ->
        (linha == null || linha in o.siglasLinhas) &&
            (termo.isEmpty() || o.nome.lowercase().contains(termo) || (o.codigo ?: "").lowercase().contains(termo)) &&
            when (filtro) {
                "PODE" -> situacao(o) == 0
                "PROXIMO" -> situacao(o) == 1
                "TRAVADO" -> situacao(o) == 2
                "CURSANDO" -> situacao(o) == 3
                "FEITAS" -> situacao(o) == 4
                else -> true
            }
    }.let { l ->
        when (ordem) {
            "CR" -> l.sortedWith(compareByDescending<CatalogoCurso.Item> { it.creditos }.thenBy { it.nome })
            "SIT" -> l.sortedWith(compareBy({ situacao(it) }, { it.nome }))
            else -> l.sortedBy { it.nome }
        }
    }
    val feitas = optativas.filter { it.nome in concluidas }
    val emCurso = optativas.filter { it.nome in cursando }

    val filtros = listOf("TODAS" to "Todas", "PODE" to "Pode fazer", "PROXIMO" to "Próximo período", "TRAVADO" to "Travadas", "CURSANDO" to "Cursando", "FEITAS" to "Já cursei")
    BoxWithConstraints {
        val colunas = colunasDeCards(maxWidth)
        Lista {
            item { CabecalhoTela("Optativas", "${optativas.size} na matriz · ${optativas.count { situacao(it) == 0 }} liberadas agora") }
            item {
                val total = PlanoFormatura.HORAS_OPTATIVAS
                val h = feitas.sumOf { it.cargaHoraria }
                val hCurso = emCurso.sumOf { it.cargaHoraria }
                Andamento("Concluídas", "$h h", "de $total h de optativas · ${plural(feitas.sumOf { it.creditos }, "crédito")} · $hCurso h cursando", h.toFloat() / total, hCurso.toFloat() / total, "Concluídas")
            }
            item {
                OutlinedTextField(
                    busca, { busca = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
                    placeholder = { Text("Buscar por nome ou código") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (busca.isNotEmpty()) IconButton(onClick = { busca = "" }) { Icon(Icons.Outlined.Close, "Limpar") } },
                )
            }
            item {
                Column {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        filtros.forEach { (k, r) -> ChipApp(filtro == k, { filtro = k }, { Text(r) }) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CatalogoCurso.LINHAS.forEach { (sigla, nome) ->
                            ChipContagem(linha == sigla, nome, optativas.count { sigla in it.siglasLinhas }, corDaLinha(sigla).takeIf { linha != sigla }) { linha = if (linha == sigla) null else sigla }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plural(visiveis.size, "matéria"), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { menuOrdem = true }) {
                                Icon(Icons.AutoMirrored.Outlined.Sort, null)
                                Text("  " + when (ordem) { "CR" -> "Créditos"; "SIT" -> "Situação"; else -> "A–Z" })
                            }
                            DropdownMenu(menuOrdem, { menuOrdem = false }) {
                                listOf("AZ" to "A–Z", "CR" to "Créditos", "SIT" to "Situação").forEach { (k, r) ->
                                    DropdownMenuItem(text = { Text(r) }, onClick = { ordem = k; menuOrdem = false })
                                }
                            }
                        }
                    }
                }
            }
            if (visiveis.isEmpty()) item {
                EstadoVazio(Icons.Outlined.SearchOff, "Nenhuma optativa com esses filtros.") {
                    TextButton(onClick = { filtro = "TODAS"; linha = null; busca = "" }) { Text("Limpar filtros") }
                }
            }
            items(visiveis.chunked(colunas), key = { l -> l.joinToString { it.nome } }) { linhaDeCards ->
                LinhaDeCards(linhaDeCards, colunas, MaterialTheme.colorScheme.surfaceContainer) { o ->
                    // Aprovada no app não tem "Já cursei": a nota já diz.
                    val podeMarcar = o.nome !in concluidas || o.nome in marcadas
                    CardMatriz(o, sit, info.getValue(o).first, banco.algoErrado, marcada = o.nome in marcadas,
                        marcar = if (podeMarcar) ({ sim -> escopo.launch { if (sim) banco.historico().marcar(Concluida(o.nome)) else banco.historico().desmarcar(o.nome) } }) else null)
                }
            }
            item { Folga() }
        }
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
private fun TelaFormatura(banco: DadosPlanejar) {
    val sit = situacaoAtual(banco)
    val semestre by banco.semestres().atual().collectAsState(initial = null)
    val atividades by banco.extras().atividades().collectAsState(initial = emptyList())
    var maxHoras by remember { mutableIntStateOf(banco.guarda.numero("max_horas", 450)) }
    fun mudarMax(v: Int) { maxHoras = v.coerceIn(240, 600); banco.guarda.guardar("max_horas", maxHoras) }
    val r = remember(sit, semestre?.nome, maxHoras) { PlanoFormatura.simular(sit.concluidas, sit.cursando, semestre?.nome, maxHoras) }
    val complementares = atividades.sumOf { it.horas }
    val faltamObrig = CatalogoCurso.itens.count { !it.optativa && it.nome !in sit.concluidas && it.nome !in sit.cursando }

    Lista {
        item { TituloTela("Até a formatura", "Simulação pelo PPC ${CatalogoCurso.atual.ppc} e pelo que você já fez") }
        item {
            CardBrilho {
                Text("Formatura prevista", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r.formatura ?: "não deu para prever", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NumeroGrande("${r.semestres.size}", if (r.semestres.size == 1) "semestre" else "semestres", modifier = Modifier.weight(1f))
                    NumeroGrande("$faltamObrig", "obrigatórias", modifier = Modifier.weight(1f))
                    NumeroGrande("${(PlanoFormatura.HORAS_OPTATIVAS - r.horasOptativasFeitas).coerceAtLeast(0)} h", "optativas", modifier = Modifier.weight(1f))
                }
                val faltaCompl = (PlanoFormatura.HORAS_COMPLEMENTARES - complementares).coerceAtLeast(0)
                Text(if (faltaCompl == 0) "Horas complementares completas ($complementares h)." else "Faltam $faltaCompl h de atividades complementares (aba Atividades).",
                    style = MaterialTheme.typography.bodySmall, color = if (faltaCompl == 0) Etiquetas.verde else Etiquetas.amarelo)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Até $maxHoras h por semestre", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    BotaoIcone(Icons.Outlined.Remove, "Menos horas", fundo = MaterialTheme.colorScheme.surfaceContainerHighest) { mudarMax(maxHoras - 30) }
                    BotaoIcone(Icons.Outlined.Add, "Mais horas", fundo = MaterialTheme.colorScheme.surfaceContainerHighest) { mudarMax(maxHoras + 30) }
                }
                Text("Supõe que você passa no que está cursando e que toda matéria é oferecida todo semestre. O PPC pede ${PlanoFormatura.HORAS_OPTATIVAS} h de optativas, ${PlanoFormatura.HORAS_COMPLEMENTARES} h de atividades complementares" + CatalogoCurso.atual.let { c -> if (c.semestresMax > 0) " e de ${c.semestresMin} a ${c.semestresMax} semestres." else "." },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (r.semLugar.isNotEmpty()) item {
            CardApp { Text("Não couberam: " + r.semLugar.joinToString(", ") { it.nome }, color = Etiquetas.vermelho, style = MaterialTheme.typography.bodySmall) }
        }
        r.semestres.forEachIndexed { n, sem ->
            item(key = sem.nome) {
                Secao(sem.nome, listOfNotNull(
                    if (sem.obrigatorias.isNotEmpty()) plural(sem.obrigatorias.size, "matéria") else null,
                    if (sem.horasOptativas > 0) "${sem.horasOptativas} h de optativas" else null,
                    "${sem.horas} h", plural(sem.creditos, "crédito"),
                ).joinToString(" · "), comecaAberta = n == 0) {
                    sem.obrigatorias.forEach { m -> LinhaSemestre(m.nome) { m.periodo?.let { Etiqueta("${it}º período", Etiquetas.azul) } } }
                    if (sem.horasOptativas > 0) LinhaSemestre("Optativas (${sem.horasOptativas / PlanoFormatura.HORAS_OPTATIVA_TIPICA} de ${PlanoFormatura.HORAS_OPTATIVA_TIPICA} h)") { Etiqueta("${sem.horasOptativas} h", Etiquetas.roxo) }
                }
            }
        }
        item { Folga() }
    }
}

@Composable
private fun LinhaSemestre(texto: String, etiqueta: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    etiqueta()
}

/** Progresso do curso pela matriz (obrigatórias e optativas). Fica na aba Carga horária. */
@Composable
fun CardProgressoCurso(concluidas: Set<String>, cursando: Set<String>) {
    val p = CatalogoCurso.progresso(concluidas, cursando)
    var verFaltando by rememberSaveable { mutableStateOf(false) }
    val fracao = p.creditosObrigatoriosFeitos.toFloat() / p.creditosObrigatoriosTotal.coerceAtLeast(1)
    CardApp {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { fracao }, modifier = Modifier.size(76.dp), strokeWidth = 8.dp, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                Text("${(fracao * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text("Progresso do curso", style = MaterialTheme.typography.titleMedium)
                Text("${p.obrigatoriasFeitas} de ${p.obrigatoriasTotal} obrigatórias · ${p.creditosObrigatoriosFeitos}/${p.creditosObrigatoriosTotal} créditos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Optativas: ${plural(p.creditosOptativosFeitos, "crédito")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.periodosRestantes > 0) Text("Faltam cerca de ${plural(p.periodosRestantes, "período")} depois dos atuais (estimativa pela matriz)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (p.faltando.isNotEmpty()) {
            Text(if (verFaltando) "Ocultar obrigatórias que faltam" else "Ver obrigatórias que faltam (${p.faltando.size})",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { verFaltando = !verFaltando })
            if (verFaltando) p.faltando.groupBy { it.periodo }.forEach { (per, itens) ->
                Text((per?.let { "${it}º período" } ?: "Sem período") + ": " + itens.joinToString(", ") { it.nome }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}


/** Nomes da matriz concluídos (aprovadas, dispensadas ou marcadas "Já cursei") e em curso. */
fun situacaoNaMatriz(minhas: List<br.ufes.appufes.data.Disciplina>, marcadas: List<String>): Pair<Set<String>, Set<String>> {
    fun nomeMatriz(nome: String, codigo: String) = CatalogoCurso.buscar(codigo, nome)?.nome
    val aprovadas = minhas.filter { it.situacao == SituacaoDisciplina.APROVADO || it.situacao == SituacaoDisciplina.DISPENSADO }
        .mapNotNull { nomeMatriz(it.nome, it.codigo) }.toSet()
    val cursando = minhas.filter { it.situacao == SituacaoDisciplina.CURSANDO && !it.arquivada }.mapNotNull { nomeMatriz(it.nome, it.codigo) }.toSet()
    return (aprovadas + marcadas) to cursando
}
