package br.ufes.appufes.ui.telas

import androidx.compose.foundation.layout.size
import br.ufes.appufes.ui.Ajustes
import br.ufes.appufes.data.TrabalhoLembretes
import br.ufes.appufes.data.DadosEstudo
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import java.time.LocalDateTime
import br.ufes.appufes.dominio.ResultadoNotas
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalLayoutApi::class)
@Composable
fun TelaMaterias(banco: BancoApp, abrirDisciplina: (id: Long) -> Unit, novaDisciplina: (semestreId: Long) -> Unit, sincronizado: Boolean = false, abrir: (rota: String) -> Unit = {}) {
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
        d.id to if (aulas.isEmpty() || d.situacao != SituacaoDisciplina.CURSANDO) null else MotorFrequencia.calcular(aulas.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, Ajustes.alertaFaltasPct / 100.0)
    }
    val categorias by remember(semestre?.id) {
        semestre?.id?.let { banco.categorias().doSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val extras by remember(semestre?.id) {
        semestre?.id?.let { banco.categorias().extrasDoSemestre(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val resultados = disciplinas.associate { d ->
        val avs = avaliacoes.filter { it.disciplinaId == d.id }
        val nota = d.notaFinal
        d.id to if (avs.isEmpty() && nota != null && d.situacao != SituacaoDisciplina.CURSANDO)
            MotorNotas.doHistorico(nota, d.situacao == SituacaoDisciplina.APROVADO || d.situacao == SituacaoDisciplina.DISPENSADO)
        else MotorNotas.calcular(avs.map { it.item() }, d.regra, config = configNotas(d, categorias, extras))
    }

    var dialogoSemestre by remember { mutableStateOf<Semestre?>(null) }
    var criandoSemestre by remember { mutableStateOf(false) }
    var excluindo by remember { mutableStateOf<Semestre?>(null) }
    var verResumo by remember { mutableStateOf(false) }
    val importarHorario = importadorDeHorario(banco) { escolhido.value = null }
    val importarHistorico = importadorDeHistorico(banco)

    // Avisos do sininho, só do semestre atual.
    val ctx = LocalContext.current
    var verAvisos by remember { mutableStateOf(false) }
    var lembretes by remember { mutableStateOf(TrabalhoLembretes.ativo(ctx)) }
    var estudo by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    LaunchedEffect(avaliacoes) {
        val hoje = LocalDate.now()
        estudo = runCatching { DadosEstudo.plano(ctx, banco, hoje).blocos.filter { it.dia == hoje }.map { it.materia to it.horas } }.getOrDefault(emptyList())
    }
    val avisos = if (semestre?.atual != true) emptyList() else buildList {
        val app = ctx.applicationContext as br.ufes.appufes.AppUfes
        br.ufes.appufes.dominio.AvisosPrazos.driveParado(app.sincronizador.ativo, app.sincronizador.ultimaEmMs, System.currentTimeMillis())?.let {
            add(Aviso("há $it\ndias", "Drive sem sincronizar", "Abra o app com internet para sincronizar seus aparelhos") { abrir("ajustes") })
        }
        br.ufes.appufes.dominio.AvisosPrazos.prazos(agora.toLocalDate()).forEach { add(Aviso(it.quando, it.titulo, it.texto) { abrir("curso") }) }
        addAll(avisosDeHoje(disciplinas, aulasSemestre, avaliacoes, estudo, agora, abrirDisciplina, abrir))
        if (semestreTerminando(semestre) && disciplinas.isNotEmpty()) add(Aviso("fim do\nperíodo", "Resumo de ${semestre.nome}", "Médias, faltas e a evolução do CR") { verResumo = true })
    }

    Scaffold { pad ->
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
                    BotaoNeutro(onClick = { criandoSemestre = true }) { Text("Criar semestre à mão") }
                    TextButton(onClick = importarHistorico) { Text("Importar histórico escolar (PDF)") }
                }
            }
        } else {
            val ativas = disciplinas.filter { !it.arquivada }
            val hoje = agora.toLocalDate()
            val ids = ativas.map { it.id }.toSet()
            val cores = coresDasMaterias(ids)
            val numeros = NumerosSemestre.de(ativas, resultados, frequencias, avaliacoes, aulasSemestre, tentativasCr, hoje)
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding())) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    modifier = Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.larguraToda(16)) {
                            Cabecalho(
                                semestre = semestre,
                                semestres = lista,
                                sincronizado = sincronizado,
                                avisosNovos = AvisosVistos.novos(avisos).size,
                                arquivadas = arquivadas,
                                escolher = { escolhido.value = it },
                                novo = { criandoSemestre = true },
                                renomear = { dialogoSemestre = semestre },
                                definirAtual = { escopo.launch { banco.semestres().definirAtual(semestre.id) } },
                                excluir = { excluindo = semestre },
                                importar = importarHorario,
                                importarHistorico = importarHistorico,
                                resumo = { verResumo = true },
                                alternarArquivadas = { mostrarArquivadas.value = !arquivadas },
                                abrirAvisos = { verAvisos = true },
                                abrir = abrir,
                            ) {
                                GradeNumeros(numeros, bloco = false, simular = { simularCr = true }, abrirMateria = abrirDisciplina,
                                    mostrarCr = Ajustes.painelCr, mostrarNumeros = Ajustes.painelNumeros, mostrarProva = Ajustes.painelProvas)
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column {
                                Text("${saudacao(agora.hour)} · ${semestre.nome}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (ativas.size == 1) "Sua 1 matéria" else "Suas ${ativas.size} matérias", style = MaterialTheme.typography.headlineLarge, fontSize = 24.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val semFalta = aulasDeHojeSemFalta(aulasSemestre, ids, hoje)
                                BotaoTopo("Lançar notas", Modifier.weight(1.15f)) { abrir("lancar") }
                                if (semFalta.isNotEmpty()) BotaoTopo("Faltei hoje", Modifier.weight(1f)) {
                                    escopo.launch { semFalta.forEach { banco.frequencia().atualizarAula(marcarFalta(it, true)) } }
                                }
                                BotaoTopo("Matéria", Modifier.weight(1.05f), principal = true, icone = Icons.Filled.Add) { novaDisciplina(semestre.id) }
                            }
                            if (disciplinas.size > 1) SeletorOrdem(Ajustes.ordemMaterias, Ajustes.notaCrescente, margem = 12.dp) { o, crescente -> Ajustes.mudarOrdemMaterias(ctx, o, crescente) }
                        }
                    }
                    if (disciplinas.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EstadoVazio(Icons.Outlined.MenuBook, "Nenhuma matéria neste semestre.") {
                                Button(onClick = { novaDisciplina(semestre.id) }) { Text("Cadastrar matéria") }
                            }
                        }
                    }
                    items(ordenarMaterias(disciplinas, Ajustes.ordemMaterias, Ajustes.notaCrescente, resultados, avaliacoes, hoje), key = { it.id }) { d ->
                        CardMateria(d, cores[d.id] ?: MaterialTheme.colorScheme.primary, resultados[d.id], frequencias[d.id],
                            avaliacoes.filter { it.disciplinaId == d.id }, aulasSemestre.filter { it.disciplinaId == d.id }, hoje) { abrirDisciplina(d.id) }
                    }
                }
            }
            if (verAvisos) PainelAvisos(avisos, hoje, lembretes, { lembretes = it; TrabalhoLembretes.mudar(ctx, it) }, { verAvisos = false }) {
                // Modo "dia de prova": hoje e amanhã.
                if (Ajustes.painelProvas) avaliacoes.filter { a -> a.nota == null && a.data != null && a.data >= hoje && a.data <= hoje.plusDays(1) }.sortedBy { it.data }.forEach { a ->
                    val d = disciplinas.firstOrNull { it.id == a.disciplinaId } ?: return@forEach
                    CardDiaDeProva(banco, d, a, resultados[d.id], if (a.data == hoje) "Hoje" else "Amanhã") { verAvisos = false; abrirDisciplina(d.id) }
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

/** Topo fixo no fundo escuro: conta, sininho, busca, ações e semestre; embaixo, os números. */
@Composable
private fun Cabecalho(
    semestre: Semestre, semestres: List<Semestre>, sincronizado: Boolean, avisosNovos: Int, arquivadas: Boolean,
    escolher: (Long) -> Unit, novo: () -> Unit, renomear: () -> Unit, definirAtual: () -> Unit, excluir: () -> Unit, importar: () -> Unit,
    importarHistorico: () -> Unit, resumo: () -> Unit, alternarArquivadas: () -> Unit, abrirAvisos: () -> Unit, abrir: (String) -> Unit,
    numeros: @Composable () -> Unit,
) {
    var menuSemestres by remember { mutableStateOf(false) }
    var menuAcoes by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(c.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.weight(1f).clickable(onClickLabel = "Conta e sincronização") { abrir("ajustes") },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Em celular estreito o brasão sai para o nome do curso caber.
                if (LocalConfiguration.current.screenWidthDp >= 380) MarcaUfes(Ajustes.Marca.BRASAO, Modifier.size(36.dp), 1)
                Column {
                    Text(CatalogoCurso.atual.curso.replace("Engenharia", "Eng."), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val cor = if (sincronizado) Etiquetas.verde else c.onSurfaceVariant
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(7.dp).background(cor, CircleShape))
                        Text(if (sincronizado) "Sincronizado" else "Sem Drive", style = MaterialTheme.typography.labelSmall, color = cor, maxLines = 1)
                    }
                }
            }
            BotaoSino(avisosNovos, abrirAvisos, c.surfaceContainer)
            BotaoIcone(Icons.Outlined.Search, "Buscar") { abrir("busca") }
            Box {
                BotaoIcone(Icons.Filled.MoreVert, "Ações do semestre") { menuAcoes = true }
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
            Box {
                Row(
                    Modifier.clip(MaterialTheme.shapes.small).background(c.surfaceContainer).clickable(onClickLabel = "Trocar de semestre") { menuSemestres = true }.padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(semestre.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Icon(Icons.Filled.ExpandMore, null, Modifier.size(18.dp))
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
        }
        numeros()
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
        Modifier.fillMaxWidth().clickable(onClick = abrir), shape = MaterialTheme.shapes.large,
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

