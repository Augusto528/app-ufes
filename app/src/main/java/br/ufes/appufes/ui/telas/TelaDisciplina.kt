package br.ufes.appufes.ui.telas

import br.ufes.appufes.ui.theme.Etiquetas

import androidx.compose.material.icons.outlined.Rule

import androidx.compose.material.icons.outlined.Assignment

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.height

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.background

import androidx.compose.animation.animateContentSize

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FabPosition
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import br.ufes.appufes.data.Contato
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.Checkbox
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.PlanoEnsino
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Horario
import br.ufes.appufes.data.TipoAula
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Categoria
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.TipoAvaliacao
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaDisciplina(banco: BancoApp, id: Long, editar: () -> Unit, voltar: () -> Unit) {
    val disciplina by remember(id) { banco.disciplinas().observar(id) }.collectAsState(initial = null)
    val avaliacoes by remember(id) { banco.avaliacoes().daDisciplina(id) }.collectAsState(initial = emptyList())
    val categorias by remember(id) { banco.categorias().daDisciplina(id) }.collectAsState(initial = emptyList())
    val extras by remember(id) { banco.categorias().extras(id) }.collectAsState(initial = emptyList())
    val escopo = rememberCoroutineScope()
    val ctx = LocalContext.current
    var editando by remember { mutableStateOf<Avaliacao?>(null) }
    var simular by remember { mutableStateOf(false) }
    val simulacoes = remember { mutableStateMapOf<Long, BigDecimal>() }
    val freq = banco.frequencia()
    val horarios by remember(id) { freq.horarios(id) }.collectAsState(initial = emptyList())
    val aulas by remember(id) { freq.aulas(id) }.collectAsState(initial = emptyList())
    val plano by remember(id) { banco.planos().observar(id) }.collectAsState(initial = null)
    var horarioEditando by remember { mutableStateOf<Horario?>(null) }
    var aulaEditando by remember { mutableStateOf<Aula?>(null) }
    var verTodasAulas by remember { mutableStateOf(false) }
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var verMais by rememberSaveable { mutableStateOf(false) }

    val d = disciplina
    val acoesPlano = d?.let { importadorDePlano(banco, it) }
    var menu by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d?.nome ?: "") },
                navigationIcon = { IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton(onClick = editar) { Icon(Icons.Outlined.Edit, "Editar matéria") }
                    if (acoesPlano != null) Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais opções") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Importar plano de ensino (PDF)") }, onClick = { menu = false; acoesPlano.lerPdf() })
                            DropdownMenuItem(text = { Text("Importar plano com IA (ChatGPT)") }, onClick = { menu = false; acoesPlano.comIa() })
                        }
                    }
                },
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (aba == 0) ExtendedFloatingActionButton(
                    onClick = { verMais = true },
                    icon = { Icon(Icons.Outlined.Calculate, null) },
                    text = { Text("Mais") },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ) else Spacer(Modifier.width(1.dp))
                ExtendedFloatingActionButton(
                    onClick = { editando = Avaliacao(disciplinaId = id, nome = "") },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Avaliação") },
                )
            }
        },
    ) { pad ->
        if (d == null) return@Scaffold
        val config = configNotas(d, categorias, extras)
        val real = MotorNotas.calcular(avaliacoes.map { it.item() }, d.regra, config = config)
        val pendentes = avaliacoes.filter { it.tipo != TipoAvaliacao.PROVA_FINAL && !it.item().corrigida }
        val projecao = if (simular) MotorNotas.calcular(avaliacoes.map { it.item() }, d.regra, simulacoes.toMap(), config) else null

        // Resumo das notas, simulação, regras do plano e categorias: ficam no botão "Mais" (canto inferior esquerdo).
        if (verMais) ModalBottomSheet(onDismissRequest = { verMais = false }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                    CardApp {
                        Row {
                            NumeroGrande(real.mediaParcial?.let(::formatarNota) ?: "—", "média parcial", corFaixa(real.mediaParcial), Modifier.weight(1f))
                            NumeroGrande(formatarNota(real.pontuacaoAcumulada), "garantido", modifier = Modifier.weight(1f))
                            NumeroGrande(formatarNota(real.maximoPossivel), "máximo possível", modifier = Modifier.weight(1f))
                        }
                        BarraNotas(real, d.mediaAprovacao)
                        Text(
                            plural(avaliacoes.count { it.item().corrigida }, "corrigida") + " · " + plural(pendentes.size, "pendente") + " · aprova com ${formatarNota(d.mediaAprovacao)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                if (pendentes.isNotEmpty()) {
                    CardApp {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("E se…", style = MaterialTheme.typography.titleMedium)
                                Text("Simule as notas que faltam", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = simular, onCheckedChange = { liga ->
                                simular = liga
                                if (liga) pendentes.forEach { a ->
                                    val sugestao = (real.necessariaNasRestantes ?: BigDecimal("7")).min(BigDecimal.TEN)
                                    simulacoes.putIfAbsent(a.id, sugestao.multiply(a.notaMaxima).divide(BigDecimal.TEN).setScale(1, RoundingMode.HALF_UP))
                                }
                            })
                        }
                        if (projecao != null) {
                            val proj = projecao.mediaProjetada
                            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(corFaixa(proj).copy(alpha = 0.14f)).padding(14.dp)) {
                                Text("Média final projetada", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(proj?.let(::formatarNota) ?: "—", style = MaterialTheme.typography.displaySmall, color = corFaixa(proj))
                                    if (proj != null && real.mediaParcial != null) {
                                        val dif = proj - real.mediaParcial!!
                                        Text((if (dif.signum() >= 0) "+" else "") + formatarNota(dif), style = MaterialTheme.typography.titleMedium,
                                            color = if (dif.signum() < 0) Etiquetas.vermelho else Etiquetas.verde, modifier = Modifier.padding(bottom = 6.dp))
                                    }
                                }
                                proj?.let {
                                    Text(
                                        if (it >= d.mediaAprovacao) "Aprovação direta (média ${formatarNota(d.mediaAprovacao)})"
                                        else if (d.temProvaFinal) "Iria para a prova final, precisando de ${formatarNota((d.mediaMinimaFinal * BigDecimal(2) - it).max(BigDecimal.ZERO))} nela"
                                        else "Abaixo da média de aprovação",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text("PROJEÇÃO, não é nota real", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            pendentes.forEach { a ->
                                val v = simulacoes[a.id] ?: BigDecimal.ZERO
                                var texto by remember(a.id, v) { mutableStateOf(formatarNota(v)) }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(a.nome, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    OutlinedTextField(texto, { t ->
                                        texto = t
                                        lerDecimal(t).getOrNull()?.takeIf { it >= BigDecimal.ZERO && it <= a.notaMaxima }?.let { simulacoes[a.id] = it }
                                    }, Modifier.width(76.dp), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium)
                                    Text("/ ${formatarNota(a.notaMaxima)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Slider(
                                    value = v.toFloat().coerceIn(0f, a.notaMaxima.toFloat()),
                                    onValueChange = { simulacoes[a.id] = BigDecimal(it.toDouble()).setScale(1, RoundingMode.HALF_UP) },
                                    valueRange = 0f..a.notaMaxima.toFloat(),
                                    steps = (a.notaMaxima.toFloat() * 10).toInt().coerceIn(1, 1000) - 1,
                                )
                            }
                            TextButton(onClick = { simulacoes.clear(); simular = false }) { Text("Resetar simulação") }
                        }
                    }
                }
                if (plano != null && (!plano?.formulaFinal.isNullOrBlank() || !plano?.pontosExtras.isNullOrBlank())) {

                    Secao("Regras do plano", "fórmula e pontos extras", Icons.Outlined.Rule) {
                        plano?.formulaFinal?.ifBlank { null }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        plano?.pontosExtras?.ifBlank { null }?.let { Text("Pontos extras: $it", style = MaterialTheme.typography.bodySmall) }
                    }
                }
                PainelCategorias(banco, d, categorias, avaliacoes)
            }
        }
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().animateContentSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val agora = LocalDateTime.now()
                val rFreq = MotorFrequencia.calcular(aulas.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, br.ufes.appufes.ui.Ajustes.alertaFaltasPct / 100.0)

                // O essencial, sempre à vista.
                item {
                    val corCab = corFaixa(real.notaFinal ?: real.mediaParcial)
                    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Brush.linearGradient(listOf(corCab.copy(alpha = 0.30f), MaterialTheme.colorScheme.surfaceContainer)))) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            AnelMedia(real.mediaParcial, d.mediaAprovacao, 84)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    when {
                                        real.notaFinal != null -> "Nota final ${formatarNota(real.notaFinal!!)}"
                                        real.notaNecessariaNaFinal != null -> "Precisa de ${formatarNota(real.notaNecessariaNaFinal!!)} na final"
                                        real.necessariaNasRestantes != null && real.mediaParcial != null ->
                                            if (real.necessariaNasRestantes!! > BigDecimal.TEN) "Não passa direto" else "Precisa de ${textoNecessaria(real.necessariaNasRestantes!!, avaliacoes.map { it.item() })} no que falta"
                                        real.mediaParcial == null -> "Sem notas ainda"
                                        else -> real.situacao.rotulo
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = (real.notaNecessariaNaFinal ?: real.necessariaNasRestantes)?.let { if (it > BigDecimal.TEN) Etiquetas.vermelho else corDificuldade(it) } ?: MaterialTheme.colorScheme.onSurface,
                                )
                                LinhaFrequencia(rFreq)
                            }
                        }
                    }
                }
                item {
                    PrimaryTabRow(selectedTabIndex = aba, containerColor = Color.Transparent) {
                        listOf("Notas", "Presença", "Outros").forEachIndexed { i, t ->
                            Tab(selected = aba == i, onClick = { aba = i }, text = { Text(t) })
                        }
                    }
                }

                // Cada avaliação no seu card, com os pontos extras dela.
                if (aba == 0) items(avaliacoes, key = { it.id }) { a ->
                    Painel {
                        LinhaAvaliacao(a, categorias.firstOrNull { it.id == a.categoriaId }?.nome, corCategoria(categorias, a.categoriaId)) { editando = a }
                        ExtrasDaAvaliacao(banco, a, extras, categorias, avaliacoes)
                    }
                }
                if (aba == 0 && avaliacoes.isEmpty()) item {
                    CardApp { EstadoVazio(Icons.Outlined.Assignment, "Sem avaliações. Importe o plano de ensino no menu ⋮ ou toque em \"Avaliação\".") }
                }
                if (aba == 0) item { PainelExtras(banco, d, extras, categorias, avaliacoes) }

                if (aba == 1) item {
                    val passadas = aulas.filter { LocalDateTime.of(it.data, it.fim) <= agora || it.data == agora.toLocalDate() }
                    Painel {
                        TextoFaltasRestantes(rFreq)
                        Text("Só marque quando faltar: aula passada sem marcação conta como presença.", style = MaterialTheme.typography.bodySmall)
                        if (passadas.isEmpty()) Text("Nenhuma aula passada ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // Só as faltas ficam à vista; as aulas sem falta ficam recolhidas (é lá que se marca uma falta nova).
                        val (faltas, semFalta) = passadas.partition { MotorFrequencia.faltaRegistrada(it.info()) }
                        if (passadas.isNotEmpty()) Text(if (faltas.isEmpty()) "Nenhuma falta marcada." else "Faltas (${faltas.size})", style = MaterialTheme.typography.titleSmall)
                        faltas.forEach { a -> LinhaPresenca(a, null, { nova -> escopo.launch { freq.atualizarAula(nova) } }) { aulaEditando = a } }
                        if (semFalta.isNotEmpty()) Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { verTodasAulas = !verTodasAulas }.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Aulas sem falta (${semFalta.size})", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            Icon(if (verTodasAulas) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (verTodasAulas) "Recolher" else "Mostrar para marcar falta")
                        }
                        if (verTodasAulas) semFalta.forEach { a ->
                            LinhaPresenca(a, null, { nova -> escopo.launch { freq.atualizarAula(nova) } }) { aulaEditando = a }
                        }
                    }
                }

                if (aba == 2) item {
                    Painel {
                        if (horarios.isEmpty()) Text("Nenhum horário. Importe o PDF de horário ou adicione aqui.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        horarios.forEach { h ->
                            Text(
                                "${nomeDia(h.diaSemana)} · ${hora(h.inicio)}–${hora(h.fim)}" + (if (h.sala.isNotBlank()) " · ${h.sala}" else "") + " · ${h.unidades} h" +
                                    " · de ${h.vigenciaInicio.format(DATA_LONGA)} a ${h.vigenciaFim.format(DATA_LONGA)}",
                                modifier = Modifier.fillMaxWidth().clickable { horarioEditando = h }.padding(vertical = 8.dp),
                            )
                        }
                        Row {
                            TextButton(onClick = {
                                escopo.launch {
                                    val s = banco.semestres().porId(d.semestreId)
                                    // Sem datas no semestre, usa o período oficial (antes caía em "hoje" e as aulas passadas sumiam).
                                    val oficial = br.ufes.appufes.dominio.CalendarioUfes.periodo(s?.nome)
                                    val ini = s?.inicio ?: oficial?.first ?: LocalDate.now()
                                    horarioEditando = Horario(
                                        disciplinaId = id, diaSemana = DayOfWeek.MONDAY, inicio = LocalTime.of(8, 0), fim = LocalTime.of(10, 0),
                                        sala = d.sala, unidades = 2, vigenciaInicio = ini, vigenciaFim = s?.fim ?: oficial?.second ?: ini.plusMonths(4),
                                    )
                                }
                            }) { Text("Adicionar horário") }
                            TextButton(onClick = {
                                val agoraHora = LocalTime.now().withSecond(0).withNano(0)
                                aulaEditando = Aula(
                                    disciplinaId = id, data = LocalDate.now(), inicio = agoraHora, fim = agoraHora.plusHours(2),
                                    unidades = 2, tipo = TipoAula.EXTRA,
                                )
                            }) { Text("Aula extra") }
                        }
                        val info = listOfNotNull(
                            d.codigo.ifBlank { null }, "${d.creditos} créditos", "${d.cargaHoraria} h",
                            if (d.optativa) "optativa" else "obrigatória", d.professor.ifBlank { null },
                        ).joinToString(" · ")
                        Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                plano?.let { p -> if (aba == 2) item { InfoPlano(p) { novo -> escopo.launch { banco.planos().salvar(novo) } } } }
                if (aba == 2) item { Contatos(banco, id, d.professor) }
                if (aba == 2) item { AnexosDaMateria(banco, id) }
            }
        }
    }

    horarioEditando?.let { h ->
        DialogoHorario(
            inicial = h,
            fechar = { horarioEditando = null },
            salvar = { novo -> escopo.launch { freq.salvarHorario(novo) }; horarioEditando = null },
            excluir = if (h.id != 0L) ({ escopo.launch { freq.removerHorario(h) }; horarioEditando = null }) else null,
        )
    }
    aulaEditando?.let { a ->
        DialogoAula(
            inicial = a,
            fechar = { aulaEditando = null },
            salvar = { nova -> escopo.launch { if (nova.id == 0L) freq.inserirAula(nova) else freq.atualizarAula(nova) }; aulaEditando = null },
            excluir = if (a.id != 0L && a.horarioId == null) ({ escopo.launch { freq.excluirAula(a) }; aulaEditando = null }) else null,
        )
    }

    editando?.let { a ->
        DialogoAvaliacao(
            inicial = a,
            categorias = categorias,
            fechar = { editando = null },
            salvar = { nova ->
                escopo.launch {
                    if (nova.id == 0L) banco.avaliacoes().inserir(nova) else banco.avaliacoes().atualizar(nova)
                    // A data vale para o app todo: as telas leem do banco; agenda e widget são refeitos já, sem esperar sair do app.
                    if (nova.data != a.data) withContext(Dispatchers.IO) {
                        br.ufes.appufes.data.Agenda.marcarMudanca(ctx)
                        runCatching { br.ufes.appufes.data.Agenda.atualizarSePreciso(ctx, banco) }
                        runCatching { br.ufes.appufes.ui.WidgetResumo.atualizarTodos(ctx) }
                    }
                }
                editando = null
            },
            excluir = if (a.id != 0L) ({ escopo.launch { banco.categorias().apagarExtrasDaAvaliacao(a.id); banco.avaliacoes().excluir(a) }; simulacoes.remove(a.id); editando = null }) else null,
        )
    }
}

/** Barra de 0 a 10: garantido (cheio), parcial (marca) e até onde dá para chegar (claro); traço = média de aprovação. */
@Composable
private fun BarraNotas(r: ResultadoNotas, mediaAprovacao: BigDecimal) {
    val trilho = MaterialTheme.colorScheme.surfaceVariant
    val cor = corFaixa(r.mediaParcial)
    val texto = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val h = 10.dp.toPx(); val y = (size.height - h) / 2
        fun x(v: BigDecimal) = size.width * (v.toFloat() / 10f).coerceIn(0f, 1f)
        val raio = androidx.compose.ui.geometry.CornerRadius(h / 2)
        drawRoundRect(trilho, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, h), raio)
        drawRoundRect(cor.copy(alpha = 0.3f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(x(r.maximoPossivel), h), raio)
        drawRoundRect(cor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Size(x(r.pontuacaoAcumulada), h), raio)
        r.mediaParcial?.let { m -> drawCircle(texto, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(x(m), size.height / 2)) }
        drawLine(texto, androidx.compose.ui.geometry.Offset(x(mediaAprovacao), 0f), androidx.compose.ui.geometry.Offset(x(mediaAprovacao), size.height), 2.dp.toPx())
    }
}


/** Tira o número da lista e fica com autor e título (até o primeiro ponto depois do título), que é o que a busca precisa. */
internal fun tituloParaBusca(ref: String): String {
    val semNumero = ref.trim().replace(Regex("""^\d+\s*[.)-]\s*"""), "")
    val partes = semNumero.split(". ").filter { it.isNotBlank() }
    return partes.take(2).joinToString(" ").take(150)
}

private fun abrirLink(ctx: android.content.Context, url: String) {
    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** Contatos da matéria: e-mail do professor, atendimento, monitor e grupo da turma. */
@Composable
private fun Contatos(banco: BancoApp, disciplinaId: Long, professor: String) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val c by remember(disciplinaId) { banco.extras().contato(disciplinaId) }.collectAsState(initial = null)
    var editando by remember { mutableStateOf(false) }
    val atual = c ?: Contato(disciplinaId)
    Painel {
        Text("Contatos", style = MaterialTheme.typography.titleSmall)
        if (professor.isNotBlank()) Text("Professor(a): $professor")
        if (atual.emailProfessor.isNotBlank()) TextButton(onClick = { abrirLink(ctx, "mailto:" + atual.emailProfessor.trim()) }, contentPadding = PaddingValues(0.dp)) { Text(atual.emailProfessor) }
        if (atual.atendimento.isNotBlank()) Text("Atendimento: ${atual.atendimento}")
        if (atual.monitor.isNotBlank()) Text("Monitor(a): ${atual.monitor}")
        if (atual.grupo.isNotBlank()) {
            val link = atual.grupo.trim()
            if (link.startsWith("http")) TextButton(onClick = { abrirLink(ctx, link) }, contentPadding = PaddingValues(0.dp)) { Text("Grupo da turma") }
            else Text("Grupo: $link")
        }
        TextButton(onClick = { editando = true }) { Text(if (c == null) "Adicionar contatos" else "Editar contatos") }
    }
    if (editando) {
        var email by remember { mutableStateOf(atual.emailProfessor) }
        var atendimento by remember { mutableStateOf(atual.atendimento) }
        var monitor by remember { mutableStateOf(atual.monitor) }
        var grupo by remember { mutableStateOf(atual.grupo) }
        AlertDialog(
            onDismissRequest = { editando = false },
            title = { Text("Contatos") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(email, { email = it }, label = { Text("E-mail do professor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(atendimento, { atendimento = it }, label = { Text("Horário de atendimento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(monitor, { monitor = it }, label = { Text("Monitor (nome e contato)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(grupo, { grupo = it }, label = { Text("Grupo da turma (link)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    editando = false
                    escopo.launch { banco.extras().salvarContato(Contato(disciplinaId, email.trim(), atendimento.trim(), monitor.trim(), grupo.trim())) }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editando = false }) { Text("Cancelar") } },
        )
    }
}

/** Só mostra o que o plano trouxe; campo ausente não aparece. */
@Composable
private fun InfoPlano(p: PlanoEnsino, salvar: (PlanoEnsino) -> Unit) {
    var verBiblio by remember { mutableStateOf(false) }
    Painel {
        Text("Plano de ensino", style = MaterialTheme.typography.titleSmall)
        val resumo = listOfNotNull(
            p.turma.ifBlank { null }?.let { "Turma $it" },
            if (p.horasTeoria != null) "teoria ${p.horasTeoria} h · exercício ${p.horasExercicio} h · laboratório ${p.horasLaboratorio} h" else null,
        )
        if (resumo.isNotEmpty()) Text(resumo.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        if (p.listaPreRequisitos.isNotEmpty()) Text("Pré-requisitos: " + p.listaPreRequisitos.joinToString("; "), style = MaterialTheme.typography.bodySmall)
        if (p.listaTopicos.isNotEmpty()) {
            Text("Conteúdo · ${p.revisados.size} de ${p.listaTopicos.size} revisados", fontWeight = FontWeight.SemiBold)
            p.listaTopicos.forEachIndexed { i, (t, h) ->
                Row(Modifier.fillMaxWidth().clickable { salvar(p.alternarRevisado(i)) }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = i in p.revisados, onCheckedChange = { salvar(p.alternarRevisado(i)) })
                    Text(t, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (h != null) Text("$h h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (p.bibliografia.isNotBlank()) {
            TextButton(onClick = { verBiblio = !verBiblio }) { Text(if (verBiblio) "Ocultar bibliografia" else "Bibliografia") }
            if (verBiblio) {
                val ctx = LocalContext.current
                p.bibliografia.lines().filter { it.isNotBlank() }.forEach { ref ->
                    Text(ref, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { abrirLink(ctx, "https://www.google.com/search?tbm=bks&q=" + Uri.encode(tituloParaBusca(ref))) }) { Text("Google Livros") }
                        TextButton(onClick = {
                            (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .setPrimaryClip(android.content.ClipData.newPlainText("livro", tituloParaBusca(ref)))
                            abrirLink(ctx, "https://biblioteca.ufes.br/")
                        }) { Text("Biblioteca UFES") }
                    }
                }
                Text("\"Biblioteca UFES\" copia o título e abre o site da biblioteca para você colar na busca do catálogo.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Topo do card de cada avaliação: nome, tipo, data e nota; o conteúdo fica recolhido até um toque. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LinhaAvaliacao(a: Avaliacao, categoria: String?, corCat: androidx.compose.ui.graphics.Color? = null, abrir: () -> Unit) {
    var verConteudo by rememberSaveable(a.id) { mutableStateOf(false) }
    val apagado = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clickable(onClick = abrir), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(a.nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Etiqueta(a.tipo.rotulo, MaterialTheme.colorScheme.primary)
                if (categoria != null && corCat != null) Etiqueta(categoria, corCat)
                else if (a.tipo != TipoAvaliacao.PROVA_FINAL && a.tipo != TipoAvaliacao.SUBSTITUTIVA) Etiqueta("peso ${formatarNota(a.peso)}", apagado)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Event, null, Modifier.size(16.dp), tint = apagado)
                Text("  " + (a.data?.let { textoDataAvaliacao(it) } ?: "Sem data (toque para definir)"), style = MaterialTheme.typography.bodyMedium,
                    color = if (a.data == null) apagado else MaterialTheme.colorScheme.onSurface)
            }
        }
        if (a.nota != null) {
            val pct = if (a.notaMaxima.signum() > 0) a.nota.multiply(BigDecimal.TEN).divide(a.notaMaxima, 2, RoundingMode.HALF_UP) else null
            Column(horizontalAlignment = Alignment.End) {
                Text(formatarNota(a.nota), style = MaterialTheme.typography.headlineSmall, color = corFaixa(pct))
                Text("de ${formatarNota(a.notaMaxima)}", style = MaterialTheme.typography.labelSmall, color = apagado)
            }
        } else {
            Column(horizontalAlignment = Alignment.End) {
                Etiqueta("Sem nota", br.ufes.appufes.ui.theme.Etiquetas.azul)
                Text("vale ${formatarNota(a.notaMaxima)}", style = MaterialTheme.typography.labelSmall, color = apagado)
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = a.observacoes.isNotBlank()) { verConteudo = !verConteudo }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Outlined.Notes, null, Modifier.size(18.dp), tint = apagado)
            Text(if (a.observacoes.isBlank()) "  Sem conteúdo (edite a avaliação para pôr)" else "  Conteúdo", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = apagado)
            if (a.observacoes.isNotBlank()) Icon(if (verConteudo) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (verConteudo) "Recolher conteúdo" else "Mostrar conteúdo", tint = apagado)
        }
        if (verConteudo && a.observacoes.isNotBlank()) Text(a.observacoes, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/** "qua, 14/10/2026 · em 3 dias" (ou hoje / amanhã / há N dias). */
internal fun textoDataAvaliacao(d: java.time.LocalDate, hoje: java.time.LocalDate = java.time.LocalDate.now()): String {
    val dias = java.time.temporal.ChronoUnit.DAYS.between(hoje, d)
    val quando = when {
        dias == 0L -> "hoje"
        dias == 1L -> "amanhã"
        dias == -1L -> "ontem"
        dias > 1 -> "em $dias dias"
        else -> "há ${-dias} dias"
    }
    return "${d.format(java.time.format.DateTimeFormatter.ofPattern("EEE, dd/MM/yyyy", PT_BR))} · $quando"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoAvaliacao(inicial: Avaliacao, categorias: List<Categoria>, fechar: () -> Unit, salvar: (Avaliacao) -> Unit, excluir: (() -> Unit)?) {
    var categoriaId by remember { mutableStateOf(inicial.categoriaId?.takeIf { id -> categorias.any { it.id == id } }) }
    var nome by remember { mutableStateOf(inicial.nome) }
    var tipo by remember { mutableStateOf(inicial.tipo) }
    var peso by remember { mutableStateOf(formatarNota(inicial.peso)) }
    var maxima by remember { mutableStateOf(formatarNota(inicial.notaMaxima)) }
    var nota by remember { mutableStateOf(inicial.nota?.let(::formatarNota) ?: "") }
    var data by remember { mutableStateOf(inicial.data?.format(DATA_LONGA) ?: "") }
    var conteudo by remember { mutableStateOf(inicial.observacoes) }
    val dataLida = lerData(data)
    val dataValida = data.isBlank() || dataLida != null
    var confirmarExclusao by remember { mutableStateOf(false) }

    val semPeso = tipo == TipoAvaliacao.PROVA_FINAL || tipo == TipoAvaliacao.SUBSTITUTIVA
    val categoria = categorias.firstOrNull { it.id == categoriaId }
    // Dentro de categoria, o peso só conta na média ponderada.
    val mostraPeso = !semPeso && (categoria == null || categoria.calculo == br.ufes.appufes.dominio.CalculoCategoria.PONDERADA)
    val pesoLido = lerDecimal(peso)
    val maximaLida = lerDecimal(maxima).getOrNull()?.takeIf { it.signum() > 0 }
    val notaLida = lerDecimal(nota)
    val notaValida = notaLida.isSuccess && notaLida.getOrNull()?.let { n -> n.signum() >= 0 } != false
    val valido = nome.isNotBlank() && (!mostraPeso || pesoLido.getOrNull() != null) && maximaLida != null && notaValida && dataValida

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial.id == 0L) "Nova avaliação" else "Editar avaliação") },
        text = {
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome (ex.: P1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Escolha("Tipo", tipo.rotulo, TipoAvaliacao.entries.map { it.rotulo }) { tipo = TipoAvaliacao.entries[it] }
                if (categorias.isNotEmpty() && !semPeso) {
                    val nomes = listOf("Sem categoria") + categorias.map { it.nome }
                    Escolha("Categoria", categoria?.nome ?: nomes[0], nomes) { i -> categoriaId = if (i == 0) null else categorias[i - 1].id }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoDecimal("Nota", nota, { nota = it }, !notaValida, Modifier.weight(1f))
                    CampoDecimal("Vale", maxima, { maxima = it }, maximaLida == null, Modifier.weight(1f))
                    if (mostraPeso) CampoDecimal("Peso", peso, { peso = it }, pesoLido.getOrNull() == null, Modifier.weight(1f))
                }
                OutlinedTextField(
                    data, { data = it }, label = { Text("Data, opcional (14/09/2026 ou 14092026)") }, singleLine = true, isError = !dataValida,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(conteudo, { conteudo = it }, label = { Text("Conteúdo (o que cai)") }, minLines = 2, maxLines = 6, modifier = Modifier.fillMaxWidth())
                Text("A data vale para todo o app: agenda, widget, lembretes e semana de provas.", style = MaterialTheme.typography.bodySmall)
                Text("Nota vazia = ainda não saiu (não conta como zero). Nota acima do valor (ex.: 10,5 de 10) é aceita.", style = MaterialTheme.typography.bodySmall)
                if (tipo == TipoAvaliacao.SUBSTITUTIVA) Text("Substitui a menor nota de prova, se for maior.", style = MaterialTheme.typography.bodySmall)
                if (tipo == TipoAvaliacao.PROVA_FINAL) Text("Nota final = (média + prova final) / 2.", style = MaterialTheme.typography.bodySmall)
                if (excluir != null) TextButton(onClick = { confirmarExclusao = true }) { Text("Excluir avaliação") }
            }
        },
        confirmButton = {
            TextButton(enabled = valido, onClick = {
                val n = notaLida.getOrNull()
                salvar(
                    inicial.copy(
                        nome = nome.trim(), tipo = tipo,
                        peso = if (semPeso) BigDecimal.ZERO else pesoLido.getOrNull() ?: inicial.peso,
                        categoriaId = if (semPeso) null else categoriaId,
                        notaMaxima = maximaLida!!, nota = n, data = if (data.isBlank()) null else dataLida, observacoes = conteudo.trim(),
                        status = if (n != null) StatusAvaliacao.CORRIGIDA else StatusAvaliacao.PENDENTE,
                    ),
                )
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
    if (confirmarExclusao && excluir != null) {
        AlertDialog(
            onDismissRequest = { confirmarExclusao = false },
            title = { Text("Excluir ${inicial.nome}?") },
            confirmButton = { TextButton(onClick = { confirmarExclusao = false; excluir() }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Escolha(rotulo: String, atual: String, opcoes: List<String>, escolher: (Int) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = aberto, onExpandedChange = { aberto = it }) {
        OutlinedTextField(
            value = atual, onValueChange = {}, readOnly = true, label = { Text(rotulo) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(aberto) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { escolher(i); aberto = false }) }
        }
    }
}

@Composable
fun CampoDecimal(rotulo: String, valor: String, mudar: (String) -> Unit, erro: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = valor, onValueChange = mudar, label = { Text(rotulo) }, isError = erro, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
    )
}

/** Conteúdo de uma aba. */
@Composable
fun Painel(conteudo: @Composable () -> Unit) = CardApp { conteudo() }

/** Bloco recolhível: começa fechado e mostra o título e, na segunda linha, um resumo curto. */
@Composable
fun Secao(titulo: String, resumo: String, icone: androidx.compose.ui.graphics.vector.ImageVector? = null, cor: androidx.compose.ui.graphics.Color? = null, conteudo: @Composable () -> Unit) {
    var aberta by rememberSaveable(titulo) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable { aberta = !aberta }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icone?.let { IconeRedondo(it, cor ?: MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (resumo.isNotBlank()) Text(resumo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(if (aberta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberta) "Recolher" else "Abrir")
        }
        if (aberta) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
    }
}

fun resumoAula(a: Aula): String = when (a.estado) {
    EstadoAula.PREVISTA -> if (MotorFrequencia.faltaRegistrada(a.info())) "Falta" else "Presente"
    EstadoAula.NAO_ACONTECEU -> "Não houve aula"
    EstadoAula.CANCELADA -> "Cancelada"
    EstadoAula.REALIZADA -> when {
        MotorFrequencia.faltaRegistrada(a.info()) -> "Falta"
        a.participei == true -> "Presente"
        a.participei == false && a.chamada == br.ufes.appufes.dominio.Chamada.NAO -> "Ausente, sem falta"
        a.participei == false -> "Ausente, chamada incerta"
        else -> "Realizada"
    }
}
