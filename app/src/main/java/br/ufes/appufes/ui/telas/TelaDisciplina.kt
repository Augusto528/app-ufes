package br.ufes.appufes.ui.telas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.AvaliacaoDao
import br.ufes.appufes.data.Categoria
import br.ufes.appufes.data.CategoriaDao
import br.ufes.appufes.data.Contato
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.ExtrasDao
import br.ufes.appufes.data.FrequenciaDao
import br.ufes.appufes.data.Horario
import br.ufes.appufes.data.PlanoEnsino
import br.ufes.appufes.data.PlanoEnsinoDao
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.data.TipoAula
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.DestinoExtra
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.TipoAvaliacao
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** O que a tela da matéria lê e grava; cada aparelho passa o seu banco. */
class DadosMateria(
    val disciplinas: DisciplinaDao, val semestres: SemestreDao, val avaliacoes: AvaliacaoDao, val categorias: CategoriaDao,
    val frequencia: FrequenciaDao, val planos: PlanoEnsinoDao, val extras: ExtrasDao,
)

/**
 * Tela da matéria, igual no celular e no PC. [alerta] é a parte do limite de faltas que já pede atenção.
 * Dependem do aparelho: [anexos] (os arquivos), [menu] (as opções do ⋮; vazio esconde o botão), [dataMudou] (refazer agenda e widget)
 * e a escolha de agrupar as avaliações por tipo em vez de categoria ([porTipo], gravada por [guardarPorTipo]; vale para todas as matérias).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaDaMateria(
    banco: DadosMateria, id: Long, alerta: Double, editar: () -> Unit, voltar: () -> Unit, anexos: @Composable (Disciplina) -> Unit,
    porTipo: Boolean, guardarPorTipo: (Boolean) -> Unit,
    menu: @Composable (Disciplina) -> List<Pair<String, () -> Unit>> = { emptyList() }, dataMudou: suspend () -> Unit = {},
) {
    val disciplina by remember(id) { banco.disciplinas.observar(id) }.collectAsState(initial = null)
    val avaliacoes by remember(id) { banco.avaliacoes.daDisciplina(id) }.collectAsState(initial = emptyList())
    val categorias by remember(id) { banco.categorias.daDisciplina(id) }.collectAsState(initial = emptyList())
    val extras by remember(id) { banco.categorias.extras(id) }.collectAsState(initial = emptyList())
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<Avaliacao?>(null) }
    var simular by remember { mutableStateOf(false) }
    val simulacoes = remember { mutableStateMapOf<Long, BigDecimal>() }
    val freq = banco.frequencia
    val horarios by remember(id) { freq.horarios(id) }.collectAsState(initial = emptyList())
    val aulas by remember(id) { freq.aulas(id) }.collectAsState(initial = emptyList())
    val feriados by remember(freq) { freq.feriados() }.collectAsState(initial = emptyList())
    val corMateria = corDaMateria(disciplina, banco.disciplinas)
    val plano by remember(id) { banco.planos.observar(id) }.collectAsState(initial = null)
    var horarioEditando by remember { mutableStateOf<Horario?>(null) }
    var aulaEditando by remember { mutableStateOf<Aula?>(null) }
    var verTodasAulas by remember { mutableStateOf(false) }
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var verMais by rememberSaveable { mutableStateOf(false) }
    var agruparPorTipo by remember { mutableStateOf(porTipo) }
    val categoriasDasPastas = if (agruparPorTipo) emptyList() else categorias
    var pastasAbertas by rememberSaveable(id) { mutableStateOf(setOf<String>()) }

    val d = disciplina
    val opcoes = d?.let { menu(it) }.orEmpty()
    var menuAberto by remember { mutableStateOf(false) }
    TelaComVoltar(
        d?.nome.orEmpty(), voltar,
        acoes = {
            BotaoIcone(Icons.Outlined.Edit, "Editar matéria", 40, clique = editar)
            if (opcoes.isNotEmpty()) Box {
                BotaoIcone(Icons.Filled.MoreVert, "Mais opções", 40) { menuAberto = true }
                DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
                    opcoes.forEach { (texto, fazer) -> DropdownMenuItem(text = { Text(texto) }, onClick = { menuAberto = false; fazer() }) }
                }
            }
        },
        flutuante = {
            Row(Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (aba == 0) BotaoFlutuante(Icons.Outlined.Calculate, "Mais", principal = false) { verMais = true } else Spacer(Modifier.width(1.dp))
                BotaoFlutuante(Icons.Filled.Add, "Avaliação") { editando = Avaliacao(disciplinaId = id, nome = "") }
            }
        },
    ) { pad ->
        if (d == null) return@TelaComVoltar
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
                PainelCategorias(banco.categorias, d, categorias, avaliacoes)
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            val largo = maxWidth >= 700.dp
            LazyColumn(
                Modifier.widthIn(max = 1040.dp).fillMaxWidth().animateContentSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val agora = LocalDateTime.now()
                val rFreq = MotorFrequencia.calcular(aulas.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, alerta)

                // O essencial, sempre à vista.
                item {
                    val corCab = corFaixa(real.notaFinal ?: real.mediaParcial)
                    val fundo = MaterialTheme.colorScheme.surfaceContainer
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).drawBehind {
                        drawRect(Brush.linearGradient(listOf(corCab.copy(alpha = 0.30f).compositeOver(fundo), fundo)))
                        val centro = Offset(size.width - 30.dp.toPx(), 10.dp.toPx())
                        drawCircle(Brush.radialGradient(listOf(corMateria.copy(alpha = 0.22f), Color.Transparent), centro, 170.dp.toPx()), 170.dp.toPx(), centro)
                    }) {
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
                                if (aulas.isNotEmpty()) {
                                    val (texto, cor) = textoPodeFaltar(rFreq)
                                    Text(texto, style = MaterialTheme.typography.bodyMedium, color = cor)
                                    Text(textoFaltas(rFreq, diasComFalta(aulas).size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else Text("Sem aulas no horário ainda", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    Segmentos(listOf("Notas", "Presença", "Outros"), aba, Modifier.fillMaxWidth()) { aba = it }
                }

                // Sem avaliação em categoria, os dois jeitos dariam as mesmas pastas.
                if (aba == 0 && avaliacoes.any { a -> categorias.any { it.id == a.categoriaId } }) item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Agrupar por", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Segmentos(listOf("Categoria", "Tipo"), if (agruparPorTipo) 1 else 0, Modifier.width(220.dp)) { agruparPorTipo = it == 1; guardarPorTipo(agruparPorTipo) }
                    }
                }
                // Avaliações em pastas que abrem e fecham; dentro, cada uma é uma linha que também abre.
                if (aba == 0) items(pastasDeAvaliacoes(avaliacoes, categoriasDasPastas), key = { it.chave }) { p ->
                    val aberta = p.chave in pastasAbertas
                    Box(Modifier.clip(MaterialTheme.shapes.large).drawWithContent { drawContent(); drawRect(corMateria, size = Size(4.dp.toPx(), size.height)) }) {
                        Secao(
                            p.nome, resumoDaPasta(p.avaliacoes), aberta, { pastasAbertas = if (aberta) pastasAbertas - p.chave else pastasAbertas + p.chave },
                            Icons.Outlined.Folder, corCategoria(categorias, p.categoria?.id) ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            direita = { NotaDaPasta(p, p.categoria?.let { MotorNotas.notaDaCategoria(avaliacoes.map { a -> a.item() }, d.regra, config, it.id) }) },
                        ) {
                            p.avaliacoes.forEach { a ->
                                key(a.id) {
                                    val categoria = categorias.firstOrNull { it.id == a.categoriaId }
                                    val pontos = extras.filter { it.destino == DestinoExtra.AVALIACAO && it.alvoId == a.id }.sumOf { it.pontos }
                                    LinhaAvaliacao(a, categoria, if (p.categoria != null) a.tipo.rotulo else categoria?.nome, pontos) {
                                        ExtrasDaAvaliacao(banco.categorias, a, extras, categorias, avaliacoes) { editando = a }
                                    }
                                }
                            }
                        }
                    }
                }
                if (aba == 0 && avaliacoes.isEmpty()) item {
                    CardApp { EstadoVazio(Icons.Outlined.Assignment, "Sem avaliações. Importe o plano de ensino no menu ⋮ ou toque em \"Avaliação\".") }
                }
                if (aba == 0) item { PainelExtras(banco.disciplinas, banco.categorias, d, extras, categorias, avaliacoes) }

                if (aba == 1) item {
                    CardApp {
                        val (texto, cor) = textoPodeFaltar(rFreq)
                        Text(texto.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = cor)
                        BarraProgresso(if (rFreq.limite == 0) 0f else (rFreq.faltasRegistradas + rFreq.faltasIncertas).toFloat() / rFreq.limite, corMateria)
                        Text(textoFaltas(rFreq, diasComFalta(aulas).size, rFreq.limite), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Só marque quando faltar: aula passada sem marcação conta como presença.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (aba == 1) item { CalendarioFaltas(aulas, mapOf(d.id to d.nome), feriados, agora.toLocalDate(), largo) }
                if (aba == 1) item {
                    val passadas = aulas.filter { LocalDateTime.of(it.data, it.fim) <= agora || it.data == agora.toLocalDate() }
                    Painel {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotaoNeutro(onClick = {
                                escopo.launch {
                                    val s = banco.semestres.porId(d.semestreId)
                                    // Sem datas no semestre, usa o período oficial (antes caía em "hoje" e as aulas passadas sumiam).
                                    val oficial = br.ufes.appufes.dominio.CalendarioUfes.periodo(s?.nome)
                                    val ini = s?.inicio ?: oficial?.first ?: LocalDate.now()
                                    horarioEditando = Horario(
                                        disciplinaId = id, diaSemana = DayOfWeek.MONDAY, inicio = LocalTime.of(8, 0), fim = LocalTime.of(10, 0),
                                        sala = d.sala, unidades = 2, vigenciaInicio = ini, vigenciaFim = s?.fim ?: oficial?.second ?: ini.plusMonths(4),
                                    )
                                }
                            }) { Text("Adicionar horário") }
                            BotaoNeutro(onClick = {
                                val agoraHora = LocalTime.now().withSecond(0).withNano(0)
                                aulaEditando = Aula(
                                    disciplinaId = id, data = LocalDate.now(), inicio = agoraHora, fim = agoraHora.plusHours(2),
                                    unidades = 2, tipo = TipoAula.EXTRA,
                                )
                            }) { Text("Aula extra") }
                        }
                        val info = listOfNotNull(
                            d.codigo.ifBlank { null }, "${d.creditos} créditos", "${d.cargaHoraria} h",
                            if (d.optativa) "optativa" else "obrigatória", d.professor.ifBlank { null }, d.sala.ifBlank { null },
                        ).joinToString(" · ")
                        Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                plano?.let { p -> if (aba == 2) item { InfoPlano(p) { novo -> escopo.launch { banco.planos.salvar(novo) } } } }
                if (aba == 2) item { Contatos(banco.extras, id, d.professor) }
                if (aba == 2) item { anexos(d) }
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
                    if (nova.id == 0L) banco.avaliacoes.inserir(nova) else banco.avaliacoes.atualizar(nova)
                    // A data vale para o app todo: as telas leem do banco; agenda e widget são refeitos já, sem esperar sair do app.
                    if (nova.data != a.data) dataMudou()
                }
                pastasAbertas = pastasAbertas + chaveDaPasta(nova, categoriasDasPastas) // para a avaliação salva não sumir numa pasta fechada
                editando = null
            },
            excluir = if (a.id != 0L) ({ escopo.launch { banco.categorias.apagarExtrasDaAvaliacao(a.id); banco.avaliacoes.excluir(a) }; simulacoes.remove(a.id); editando = null }) else null,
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

/** Contatos da matéria: e-mail do professor, atendimento, monitor e grupo da turma. */
@Composable
private fun Contatos(dao: ExtrasDao, disciplinaId: Long, professor: String) {
    val abrir = LocalUriHandler.current
    val escopo = rememberCoroutineScope()
    val c by remember(disciplinaId) { dao.contato(disciplinaId) }.collectAsState(initial = null)
    var editando by remember { mutableStateOf(false) }
    val atual = c ?: Contato(disciplinaId)
    Painel {
        Text("Contatos", style = MaterialTheme.typography.titleSmall)
        if (professor.isNotBlank()) Text("Professor(a): $professor")
        if (atual.emailProfessor.isNotBlank()) TextButton(onClick = { runCatching { abrir.openUri("mailto:" + atual.emailProfessor.trim()) } }, contentPadding = PaddingValues(0.dp)) { Text(atual.emailProfessor) }
        if (atual.atendimento.isNotBlank()) Text("Atendimento: ${atual.atendimento}")
        if (atual.monitor.isNotBlank()) Text("Monitor(a): ${atual.monitor}")
        if (atual.grupo.isNotBlank()) {
            val link = atual.grupo.trim()
            if (link.startsWith("http")) TextButton(onClick = { runCatching { abrir.openUri(link) } }, contentPadding = PaddingValues(0.dp)) { Text("Grupo da turma") }
            else Text("Grupo: $link")
        }
        BotaoNeutro(onClick = { editando = true }) { Text(if (c == null) "Adicionar contatos" else "Editar contatos") }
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
                    escopo.launch { dao.salvarContato(Contato(disciplinaId, email.trim(), atendimento.trim(), monitor.trim(), grupo.trim())) }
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
            BotaoNeutro(onClick = { verBiblio = !verBiblio }) { Text(if (verBiblio) "Ocultar bibliografia" else "Bibliografia") }
            if (verBiblio) {
                val abrir = LocalUriHandler.current
                val copia = LocalClipboardManager.current
                p.bibliografia.lines().filter { it.isNotBlank() }.forEach { ref ->
                    Text(ref, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { runCatching { abrir.openUri("https://www.google.com/search?tbm=bks&q=" + URLEncoder.encode(tituloParaBusca(ref), "UTF-8")) } }) { Text("Google Livros") }
                        TextButton(onClick = {
                            copia.setText(AnnotatedString(tituloParaBusca(ref)))
                            runCatching { abrir.openUri("https://biblioteca.ufes.br/") }
                        }) { Text("Biblioteca UFES") }
                    }
                }
                Text("\"Biblioteca UFES\" copia o título e abre o site da biblioteca para você colar na busca do catálogo.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Avaliações mostradas juntas: as de uma [categoria] ou, sem categoria, as do mesmo tipo. */
internal class PastaAvaliacoes(val chave: String, val nome: String, val categoria: Categoria?, val avaliacoes: List<Avaliacao>)

internal fun chaveDaPasta(a: Avaliacao, categorias: List<Categoria>) =
    if (categorias.any { it.id == a.categoriaId }) "categoria ${a.categoriaId}" else "tipo ${a.tipo.name}"

/** As pastas seguem a ordem das [avaliacoes] (por data): vem antes a que tem a primeira delas. */
internal fun pastasDeAvaliacoes(avaliacoes: List<Avaliacao>, categorias: List<Categoria>): List<PastaAvaliacoes> =
    avaliacoes.groupBy { chaveDaPasta(it, categorias) }.map { (chave, delas) ->
        val categoria = categorias.firstOrNull { it.id == delas[0].categoriaId }
        PastaAvaliacoes(chave, categoria?.nome ?: nomeDoGrupo(delas[0].tipo), categoria, delas)
    }

private fun nomeDoGrupo(t: TipoAvaliacao) = when (t) {
    TipoAvaliacao.PROVA -> "Provas"
    TipoAvaliacao.TRABALHO -> "Trabalhos"
    TipoAvaliacao.LISTA -> "Listas de exercícios"
    TipoAvaliacao.SEMINARIO -> "Seminários"
    TipoAvaliacao.PRATICA -> "Atividades práticas"
    TipoAvaliacao.OUTRA -> "Outras"
    TipoAvaliacao.SUBSTITUTIVA, TipoAvaliacao.PROVA_FINAL -> t.rotulo
}

/** "3 avaliações · 1 sem nota · próxima em 3 dias"; com uma só, a data dela. */
internal fun resumoDaPasta(avaliacoes: List<Avaliacao>, hoje: LocalDate = LocalDate.now()): String {
    avaliacoes.singleOrNull()?.let { a -> return "1 avaliação · " + (a.data?.let { textoDataAvaliacao(it, hoje) } ?: "sem data") }
    val semNota = avaliacoes.filter { it.nota == null }
    val proxima = semNota.mapNotNull { it.data }.filter { it >= hoje }.minOrNull()
    return listOfNotNull(
        plural(avaliacoes.size, "avaliação", "avaliações"),
        if (semNota.isEmpty()) null else "${semNota.size} sem nota",
        proxima?.let { "próxima " + textoDataAvaliacao(it, hoje).substringAfterLast(" · ") },
    ).joinToString(" · ")
}

/** Nota da categoria (0 a 10) ou, na pasta por tipo com uma avaliação só, a nota dela. */
@Composable
private fun NotaDaPasta(p: PastaAvaliacoes, daCategoria: BigDecimal?) {
    val unica = p.avaliacoes.singleOrNull()?.takeIf { p.categoria == null && it.nota != null }
    val nota = daCategoria ?: unica?.nota ?: return
    val maxima = unica?.notaMaxima ?: BigDecimal.TEN
    Column(horizontalAlignment = Alignment.End) {
        Text(formatarNota(nota), style = MaterialTheme.typography.titleLarge, color = corFaixa(if (maxima.signum() > 0) nota.multiply(BigDecimal.TEN).divide(maxima, 2, RoundingMode.HALF_UP) else null))
        Text("de ${formatarNota(maxima)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Uma avaliação dentro da pasta: uma linha com nome, data e nota, que abre ao tocar e mostra o conteúdo e [detalhes].
 * [grupo]: o que a pasta não diz (o tipo, na pasta da categoria; a categoria, na pasta do tipo).
 */
@Composable
private fun LinhaAvaliacao(a: Avaliacao, categoria: Categoria?, grupo: String?, pontosExtras: BigDecimal, detalhes: @Composable () -> Unit) {
    var aberta by rememberSaveable(a.id) { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    // Dentro de categoria, o peso só conta na média ponderada.
    val temPeso = a.tipo != TipoAvaliacao.PROVA_FINAL && a.tipo != TipoAvaliacao.SUBSTITUTIVA &&
        (categoria == null || categoria.calculo == br.ufes.appufes.dominio.CalculoCategoria.PONDERADA)
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surfaceContainerHigh).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable { aberta = !aberta }.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(a.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(grupo, a.data?.let { textoDataAvaliacao(it) } ?: "sem data", if (temPeso) "peso ${formatarNota(a.peso)}" else null).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                )
            }
            if (pontosExtras.signum() != 0) Etiqueta((if (pontosExtras.signum() > 0) "+" else "") + formatarNota(pontosExtras), Etiquetas.verde)
            if (a.nota != null) {
                val pct = if (a.notaMaxima.signum() > 0) a.nota.multiply(BigDecimal.TEN).divide(a.notaMaxima, 2, RoundingMode.HALF_UP) else null
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatarNota(a.nota), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = corFaixa(pct))
                    Text("de ${formatarNota(a.notaMaxima)}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                }
            } else Column(horizontalAlignment = Alignment.End) {
                Etiqueta("Sem nota", Etiquetas.azul)
                Text("vale ${formatarNota(a.notaMaxima)}", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
            }
            Icon(if (aberta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberta) "Recolher" else "Abrir", Modifier.size(20.dp), tint = c.onSurfaceVariant)
        }
        if (aberta) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.Notes, "Conteúdo", Modifier.size(18.dp), tint = c.onSurfaceVariant)
                Text(a.observacoes.ifBlank { "Sem conteúdo ainda" }, style = MaterialTheme.typography.bodyMedium, color = if (a.observacoes.isBlank()) c.onSurfaceVariant else c.onSurface)
            }
            detalhes()
        }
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
    // O ano só aparece quando não é o de agora.
    return "${d.format(DateTimeFormatter.ofPattern(if (d.year == hoje.year) "EEE, dd/MM" else "EEE, dd/MM/yyyy", PT_BR))} · $quando"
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
