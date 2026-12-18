package br.ufes.appufes.ui.telas

import androidx.compose.material.icons.outlined.MenuBook

import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Link

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.Brush

import androidx.compose.material3.SliderDefaults

import androidx.compose.foundation.layout.heightIn

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.background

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Semestre
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorCR
import kotlin.math.roundToInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableStateMapOf
import br.ufes.appufes.ui.theme.Etiquetas
import br.ufes.appufes.dominio.CatalogoCurso
import androidx.compose.material3.CardDefaults
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.SituacaoFrequencia
import java.time.LocalDateTime
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.dominio.Situacao
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalLayoutApi::class)
@Composable
fun TelaMaterias(banco: BancoApp, abrirDisciplina: (id: Long) -> Unit, novaDisciplina: (semestreId: Long) -> Unit, abrir: (rota: String) -> Unit = {}) {
    val semestres by banco.semestres().todos().collectAsState(initial = null)
    val todasDisciplinas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val tentativasCr = todasDisciplinas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }.map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) }
    val cr = MotorCR.calcular(tentativasCr)
    val escolhido = remember { MutableStateFlow<Long?>(null) }
    var simularCr by remember { mutableStateOf(false) }
    val mostrarArquivadas = remember { MutableStateFlow(false) }
    val escolhidoId by escolhido.collectAsState()
    val arquivadas by mostrarArquivadas.collectAsState()
    val escopo = rememberCoroutineScope()

    val lista = semestres ?: return
    val semestre: Semestre? = lista.firstOrNull { it.id == escolhidoId } ?: lista.firstOrNull { it.atual } ?: lista.firstOrNull()

    val disciplinas by remember(semestre?.id) {
        combine(flowOf(semestre?.id), mostrarArquivadas) { id, arq -> id to arq }
            .flatMapLatest { (id, arq) -> if (id == null) flowOf(emptyList()) else banco.disciplinas().doSemestre(id, arq) }
    }.collectAsState(initial = emptyList())

    val avaliacoes by remember(semestre?.id) {
        semestre?.id?.let { banco.avaliacoes().doSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val aulasSemestre by remember(semestre?.id) {
        semestre?.id?.let { banco.frequencia().aulasDoSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val agora = LocalDateTime.now()
    val frequencias = disciplinas.associate { d ->
        val aulas = aulasSemestre.filter { it.disciplinaId == d.id }
        d.id to if (aulas.isEmpty()) null else MotorFrequencia.calcular(aulas.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, br.ufes.appufes.ui.Ajustes.alertaFaltasPct / 100.0)
    }
    val categorias by remember(semestre?.id) {
        semestre?.id?.let { banco.categorias().doSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val extras by remember(semestre?.id) {
        semestre?.id?.let { banco.categorias().extrasDoSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val resultados = disciplinas.associate { d ->
        d.id to MotorNotas.calcular(avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, categorias, extras))
    }

    var dialogoSemestre by remember { mutableStateOf<Semestre?>(null) }
    var criandoSemestre by remember { mutableStateOf(false) }
    var excluindo by remember { mutableStateOf<Semestre?>(null) }
    var verResumo by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val importarHorario = importadorDeHorario(banco) { aviso = "$it Confira créditos e critérios de cada matéria e cadastre os feriados na aba Faltas."; escolhido.value = null }
    val importarHistorico = importadorDeHistorico(banco) { aviso = it }

    Scaffold(
        floatingActionButton = {
            if (semestre != null) {
                ExtendedFloatingActionButton(
                    onClick = { novaDisciplina(semestre.id) },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Matéria") },
                )
            }
        },
    ) { pad ->
        if (semestre == null) {
            Box(Modifier.fillMaxSize().padding(pad).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Comece pelo seu semestre", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = importarHorario) { Text("Importar horário individual (PDF)") }
                    Text(
                        "Baixe o PDF \"Horário Individual\" no Portal do Aluno: o app cadastra o semestre, as matérias e os horários.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(onClick = { criandoSemestre = true }) { Text("Criar semestre à mão") }
                    TextButton(onClick = importarHistorico) { Text("Importar histórico escolar (PDF)") }
                }
            }
        } else {
            val ativas = disciplinas.filter { !it.arquivada }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                modifier = Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).padding(pad),
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Cabecalho(
                        semestre = semestre,
                        semestres = lista,
                        quantidade = ativas.size,
                        escolher = { escolhido.value = it },
                        novo = { criandoSemestre = true },
                        renomear = { dialogoSemestre = semestre },
                        definirAtual = { escopo.launch { banco.semestres().definirAtual(semestre.id) } },
                        excluir = { excluindo = semestre },
                        importar = importarHorario,
                        importarHistorico = importarHistorico,
                        resumo = { verResumo = true },
                        arquivadas = arquivadas,
                        alternarArquivadas = { mostrarArquivadas.value = !arquivadas },
                        abrir = abrir,
                    )
                }
                if (semestre.atual) item(span = { GridItemSpan(maxLineSpan) }) {
                    CardHoje(banco, disciplinas, aulasSemestre, avaliacoes, abrirDisciplina, abrir)
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val comMedia = ativas.mapNotNull { d -> resultados[d.id]?.mediaParcial?.let { d to it } }
                    val pesoTotal = comMedia.sumOf { (d, _) -> d.creditos.coerceAtLeast(1) }
                    val mediaGeral = if (comMedia.isEmpty()) null else
                        comMedia.sumOf { (d, m) -> m * BigDecimal(d.creditos.coerceAtLeast(1)) }.divide(BigDecimal(pesoTotal), 10, RoundingMode.HALF_UP)
                    val atencao = ativas.count { d ->
                        resultados[d.id]?.let { MotorNotas.precisaAtencao(it, d.mediaAprovacao) } == true ||
                            (frequencias[d.id]?.situacao ?: SituacaoFrequencia.OK) != SituacaoFrequencia.OK
                    }
                    // Duas casas sem arredondar, como o histórico da UFES (7,5669 aparece como 7.56).
                    // PROJEÇÃO: CR oficial + matérias em curso com a média do que já foi corrigido (pendente não conta como zero).
                    val emCurso = ativas.filter { it.situacao == SituacaoDisciplina.CURSANDO && it.creditos > 0 }
                        .mapNotNull { d -> resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial }?.let { MotorCR.Tentativa(it, d.creditos) } }
                    val crProjetado = if (emCurso.isEmpty()) null else MotorCR.calcular(tentativasCr + emCurso)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (br.ufes.appufes.ui.Ajustes.painelCr) CardCr(cr, crProjetado) { simularCr = true }
                        if (br.ufes.appufes.ui.Ajustes.painelNumeros) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Resumo(mediaGeral?.let(::formatarNota) ?: "—", "média parcial", Modifier.weight(1f), cor = corFaixa(mediaGeral))
                            Resumo("${ativas.sumOf { frequencias[it.id]?.faltasRegistradas ?: 0 }} h", "de falta", Modifier.weight(1f))
                            Resumo("$atencao", if (atencao == 1) "pede atenção" else "pedem atenção", Modifier.weight(1f), cor = if (atencao > 0) Etiquetas.amarelo else Etiquetas.verde)
                        }
                    }
                }
                if (semestreTerminando(semestre) && ativas.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    CardApp(Modifier.clickable { verResumo = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconeRedondo(Icons.Outlined.Insights, Etiquetas.roxo)
                            Column(Modifier.weight(1f)) {
                                Text("Resumo de ${semestre.nome}", style = MaterialTheme.typography.titleMedium)
                                Text("Médias, faltas e a evolução do CR neste fim de período", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                // Modo "dia de prova": hoje e amanhã.
                val hojeData = agora.toLocalDate()
                if (br.ufes.appufes.ui.Ajustes.painelProvas) avaliacoes.filter { a -> a.nota == null && a.data != null && a.data >= hojeData && a.data <= hojeData.plusDays(1) }
                    .sortedBy { it.data }
                    .forEach { a ->
                        val d = disciplinas.firstOrNull { it.id == a.disciplinaId } ?: return@forEach
                        item(span = { GridItemSpan(maxLineSpan) }, key = "prova-${a.id}") {
                            CardDiaDeProva(banco, d, a, resultados[d.id], if (a.data == hojeData) "Hoje" else "Amanhã") { abrirDisciplina(d.id) }
                        }
                    }
                if (disciplinas.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EstadoVazio(Icons.Outlined.MenuBook, "Nenhuma matéria neste semestre.") {
                            Button(onClick = { novaDisciplina(semestre.id) }) { Text("Cadastrar matéria") }
                        }
                    }
                }
                val (optativas, obrigatorias) = disciplinas.partition { it.optativa }
                val grupos = if (optativas.isEmpty()) listOf(null to disciplinas) else listOf("Obrigatórias" to obrigatorias, "Optativas" to optativas)
                grupos.forEach { (titulo, lista) ->
                    if (titulo != null && lista.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "grupo-$titulo") {
                        TituloSecao(titulo)
                    }
                    items(lista, key = { it.id }) { d -> CardDisciplina(d, resultados[d.id], frequencias[d.id], avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }) { abrirDisciplina(d.id) } }
                }
            }
        }
    }

    if (simularCr) {
        val historico = todasDisciplinas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
            .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) }
        SimuladorCr(
            cursando = disciplinas.filter { it.situacao == SituacaoDisciplina.CURSANDO && !it.arquivada && it.creditos > 0 },
            sugestao = { d -> resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial } },
            historico = historico, crAtual = cr, fechar = { simularCr = false },
        )
    }

    if (verResumo && semestre != null) ResumoSemestre(semestre, lista, disciplinas, todasDisciplinas, resultados, frequencias) { verResumo = false }

    aviso?.let { msg ->
        AlertDialog(
            onDismissRequest = { aviso = null },
            title = { Text("Importação concluída") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { aviso = null }) { Text("OK") } },
        )
    }
    if (criandoSemestre || dialogoSemestre != null) {
        DialogoNomeSemestre(
            inicial = dialogoSemestre?.nome ?: "",
            fechar = { criandoSemestre = false; dialogoSemestre = null },
            salvar = { nome ->
                val editando = dialogoSemestre
                escopo.launch {
                    runCatching {
                        if (editando == null) escolhido.value = banco.semestres().criar(nome)
                        else banco.semestres().atualizar(editando.copy(nome = nome))
                    }
                }
                criandoSemestre = false; dialogoSemestre = null
            },
            nomesExistentes = lista.filter { it.id != dialogoSemestre?.id }.map { it.nome },
        )
    }
    excluindo?.let { s ->
        AlertDialog(
            onDismissRequest = { excluindo = null },
            title = { Text("Excluir ${s.nome}?") },
            text = { Text("Todas as matérias deste semestre e seus dados serão apagados. Isso não pode ser desfeito; faça um backup antes se tiver dúvida.") },
            confirmButton = {
                TextButton(onClick = {
                    escopo.launch { banco.semestres().excluir(s) }
                    escolhido.value = null; excluindo = null
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { excluindo = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Cabecalho(
    semestre: Semestre,
    semestres: List<Semestre>,
    quantidade: Int,
    escolher: (Long) -> Unit,
    novo: () -> Unit,
    renomear: () -> Unit,
    definirAtual: () -> Unit,
    excluir: () -> Unit,
    importar: () -> Unit,
    importarHistorico: () -> Unit,
    resumo: () -> Unit,
    arquivadas: Boolean,
    alternarArquivadas: () -> Unit,
    abrir: (String) -> Unit,
) {
    var menuSemestres by remember { mutableStateOf(false) }
    var menuAcoes by remember { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                OutlinedButton(onClick = { menuSemestres = true }) {
                    Text(semestre.nome + if (semestre.atual) " (atual)" else "")
                    Icon(Icons.Filled.ArrowDropDown, null)
                }
                DropdownMenu(expanded = menuSemestres, onDismissRequest = { menuSemestres = false }) {
                    semestres.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.nome + if (s.atual) " (atual)" else "") },
                            onClick = { escolher(s.id); menuSemestres = false },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Novo semestre…") }, onClick = { menuSemestres = false; novo() })
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { abrir("busca") }) { Icon(Icons.Outlined.Search, "Buscar") }
            IconButton(onClick = { abrir("anexos") }) { Icon(Icons.Outlined.AttachFile, "Anexos") }
            IconButton(onClick = { abrir("estudo") }) { Icon(Icons.Outlined.School, "Agenda de estudo") }
            IconButton(onClick = { abrir("links") }) { Icon(Icons.Outlined.Link, "Links da UFES") }
            Box {
                IconButton(onClick = { menuAcoes = true }) { Icon(Icons.Filled.MoreVert, "Ações do semestre") }
                DropdownMenu(expanded = menuAcoes, onDismissRequest = { menuAcoes = false }) {
                    if (!semestre.atual) {
                        DropdownMenuItem(text = { Text("Definir como atual") }, onClick = { menuAcoes = false; definirAtual() })
                    }
                    DropdownMenuItem(text = { Text("Importar horário (PDF)") }, onClick = { menuAcoes = false; importar() })
                    DropdownMenuItem(text = { Text("Renomear") }, onClick = { menuAcoes = false; renomear() })
                    DropdownMenuItem(text = { Text("Resumo do semestre") }, onClick = { menuAcoes = false; resumo() })
                    DropdownMenuItem(text = { Text("Importar histórico escolar (PDF)") }, onClick = { menuAcoes = false; importarHistorico() })
                    DropdownMenuItem(
                        text = { Text(if (arquivadas) "Ocultar arquivadas" else "Mostrar arquivadas") },
                        onClick = { menuAcoes = false; alternarArquivadas() },
                    )
                    DropdownMenuItem(text = { Text("Excluir semestre") }, onClick = { menuAcoes = false; excluir() })
                }
            }
        }
        Spacer(Modifier.padding(4.dp))
        TituloTela(if (quantidade == 1) "Sua 1 matéria" else "Suas $quantidade matérias", "Semestre ${semestre.nome}")
    }
}

@Composable
private fun Resumo(valor: String, rotulo: String, modifier: Modifier = Modifier, cor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp)) {
        Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = cor, maxLines = 1)
        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** CR em destaque; a projeção fica menor e apagada, com a diferença. Toque abre o simulador. */
@Composable
private fun CardCr(cr: BigDecimal?, projecao: BigDecimal?, abrir: () -> Unit) {
    val base = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(base.copy(alpha = 0.34f), MaterialTheme.colorScheme.surfaceContainer)))
            .clickable(onClick = abrir).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("CR acumulado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(crTexto(cr), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
            if (projecao != null) {
                val dif = cr?.let { projecao.setScale(2, RoundingMode.DOWN) - it.setScale(2, RoundingMode.DOWN) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("projeção ${crTexto(projecao)}", style = MaterialTheme.typography.bodySmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    dif?.takeIf { it.signum() != 0 }?.let { d ->
                        Etiqueta((if (d.signum() > 0) "↑ +" else "↓ ") + d.toPlainString().replace('.', ','), if (d.signum() > 0) Etiquetas.verde else Etiquetas.vermelho)
                    }
                }
                Text("com as notas parciais", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconeRedondo(Icons.Outlined.Insights, base, 44)
            Text("E se…", style = MaterialTheme.typography.labelMedium, color = base)
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardDisciplina(d: Disciplina, r: ResultadoNotas?, f: ResultadoFrequencia?, avs: List<br.ufes.appufes.dominio.ItemAvaliacao>, abrir: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = abrir)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AnelMedia(r?.mediaParcial, d.mediaAprovacao)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(d.nome, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    listOfNotNull(d.codigo.ifBlank { null }, plural(d.creditos, "crédito"), "${d.cargaHoraria} h").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val (texto, cor) = when {
                    d.arquivada -> "Arquivada" to Etiquetas.azul
                    d.situacao != SituacaoDisciplina.CURSANDO -> d.situacao.rotulo to (if (d.situacao == SituacaoDisciplina.APROVADO) Etiquetas.verde else Etiquetas.vermelho)
                    r == null || r.mediaParcial == null -> "Sem notas" to Etiquetas.azul
                    r.notaNecessariaNaFinal != null -> "Precisa de ${formatarNota(r.notaNecessariaNaFinal!!)} na final" to Etiquetas.vermelho
                    r.necessariaNasRestantes != null ->
                        if (r.necessariaNasRestantes!! > BigDecimal.TEN) "Não passa direto" to Etiquetas.vermelho
                        else "Precisa de ${textoNecessaria(r.necessariaNasRestantes!!, avs)}" to corDificuldade(r.necessariaNasRestantes!!)
                    else -> r.situacao.rotulo to Etiquetas.verde
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Etiqueta(texto, cor)
                    if (d.optativa) {
                        val linhas = CatalogoCurso.buscar(d.codigo, d.nome)?.siglasLinhas.orEmpty()
                        if (linhas.isEmpty()) Etiqueta("Optativa", Etiquetas.roxo)
                        linhas.forEach { Etiqueta(CatalogoCurso.LINHAS[it] ?: it, corDaLinha(it)) }
                    }
                }
                if (f != null) LinhaFrequencia(f)
            }
        }
    }
}

@Composable
private fun DialogoNomeSemestre(
    inicial: String,
    nomesExistentes: List<String>,
    fechar: () -> Unit,
    salvar: (String) -> Unit,
) {
    var nome by remember { mutableStateOf(inicial) }
    val repetido = nomesExistentes.any { it.equals(nome.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial.isEmpty()) "Novo semestre" else "Renomear semestre") },
        text = {
            OutlinedTextField(
                value = nome,
                onValueChange = { nome = it },
                label = { Text("Nome (ex.: 2026/2)") },
                isError = repetido,
                supportingText = { if (repetido) Text("Já existe um semestre com esse nome") },
                singleLine = true,
                modifier = Modifier.width(280.dp),
            )
        },
        confirmButton = { TextButton(enabled = nome.isNotBlank() && !repetido, onClick = { salvar(nome.trim()) }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}


/** "E se": nota final esperada em cada matéria em curso e o CR que daria. É PROJEÇÃO, não altera nada. */
@Composable
private fun SimuladorCr(
    cursando: List<Disciplina>, sugestao: (Disciplina) -> BigDecimal?, historico: List<MotorCR.Tentativa>, crAtual: BigDecimal?, fechar: () -> Unit,
) {
    // Começa igual à projeção do painel: nota exata de cada matéria; sem nota = fora da conta (não vira 7 nem 0).
    val inicial = remember(cursando) { cursando.associate { it.id to sugestao(it) } }
    val notas = remember { mutableStateMapOf<Long, BigDecimal?>().apply { putAll(inicial) } }
    val projetado = MotorCR.calcular(historico + cursando.mapNotNull { d -> notas[d.id]?.let { MotorCR.Tentativa(it, d.creditos) } })
    val dif = if (projetado != null && crAtual != null) projetado.setScale(2, RoundingMode.DOWN) - crAtual.setScale(2, RoundingMode.DOWN) else null
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("E se…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(corFaixa(projetado).copy(alpha = 0.14f)).padding(14.dp)) {
                    Text("CR projetado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(crTexto(projetado), style = MaterialTheme.typography.displaySmall, color = corFaixa(projetado))
                        dif?.let { d ->
                            Text((if (d.signum() >= 0) "+" else "") + d.toPlainString().replace('.', ','), style = MaterialTheme.typography.titleMedium,
                                color = if (d.signum() < 0) Etiquetas.vermelho else Etiquetas.verde, modifier = Modifier.padding(bottom = 6.dp))
                        }
                    }
                    Text("atual ${crTexto(crAtual)} · projeção, não é nota real", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (cursando.isEmpty()) Text("Nenhuma matéria em curso com créditos.")
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    cursando.forEach { d ->
                        val v = notas[d.id]
                        var texto by remember(d.id, v) { mutableStateOf(v?.let(::formatarNota) ?: "") }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(d.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(if (v == null) "sem nota · fora da conta" else "${d.creditos} cr" + (inicial[d.id]?.let { " · parcial ${formatarNota(it)}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedTextField(texto, { t -> texto = t; lerNota(t).getOrNull()?.let { notas[d.id] = it } }, Modifier.width(76.dp), singleLine = true,
                                isError = texto.isNotBlank() && lerNota(texto).getOrNull() == null, textStyle = MaterialTheme.typography.bodyMedium,
                                placeholder = { Text("—") })
                        }
                        if (v != null) Slider(
                            value = v.toFloat().coerceIn(0f, 10f),
                            onValueChange = { notas[d.id] = BigDecimal((it * 10).roundToInt()).divide(BigDecimal.TEN) },
                            valueRange = 0f..10f, steps = 99, colors = SliderDefaults.colors(thumbColor = corFaixa(v), activeTrackColor = corFaixa(v)),
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { notas.clear(); notas.putAll(inicial) }) { Text("Voltar ao início") } },
        confirmButton = { TextButton(onClick = fechar) { Text("Fechar") } },
    )
}


/** Véspera/dia de prova: assunto, tópicos do plano ainda não revisados e a média que falta. */
@Composable
private fun CardDiaDeProva(banco: BancoApp, d: Disciplina, a: br.ufes.appufes.data.Avaliacao, r: ResultadoNotas?, quando: String, abrir: () -> Unit) {
    val plano by remember(d.id) { banco.planos().observar(d.id) }.collectAsState(initial = null)
    Card(
        Modifier.fillMaxWidth().clickable(onClick = abrir),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$quando: ${a.nome} de ${d.nome}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (a.observacoes.isNotBlank()) Text("Assunto: ${a.observacoes}")
            plano?.let { p ->
                val faltam = p.listaTopicos.withIndex().filter { it.index !in p.revisados }.map { it.value.first }
                if (p.listaTopicos.isNotEmpty()) Text(
                    if (faltam.isEmpty()) "Checklist: todos os tópicos revisados ✓" else "Falta revisar: " + faltam.joinToString("; "),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            r?.necessariaNasRestantes?.let { n ->
                Text(
                    if (n > BigDecimal.TEN) "Não dá mais para passar direto; mire a final."
                    else "Para passar direto, precisa de média ${formatarNota(n)} no que falta (esta e as próximas).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Cor do "Precisa de X": fácil (até 5), médio (até 7), difícil (até 8,5), muito difícil (acima). */
fun corDificuldade(n: BigDecimal): Color = when {
    n <= BigDecimal(5) -> Etiquetas.verde
    n <= BigDecimal(7) -> Etiquetas.azul
    n <= BigDecimal("8.5") -> Etiquetas.amarelo
    else -> Etiquetas.laranja
}
