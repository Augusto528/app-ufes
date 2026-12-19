package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.dominio.SituacaoFrequencia
import br.ufes.appufes.ui.telas.AnelMedia
import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.Etiqueta
import br.ufes.appufes.ui.telas.EstadoVazio
import br.ufes.appufes.ui.telas.TituloSecao
import br.ufes.appufes.ui.telas.TituloTela
import br.ufes.appufes.ui.telas.corDaLinha
import br.ufes.appufes.ui.telas.corFaixa
import br.ufes.appufes.ui.telas.formatarNota
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.telas.plural
import br.ufes.appufes.ui.telas.textoNecessaria
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime

private fun crTexto(v: BigDecimal?) = v?.setScale(2, RoundingMode.DOWN)?.toPlainString()?.replace('.', ',') ?: "—"

private fun corDificuldade(n: BigDecimal): Color = when {
    n <= BigDecimal(5) -> Etiquetas.verde
    n <= BigDecimal(7) -> Etiquetas.azul
    n <= BigDecimal("8.5") -> Etiquetas.amarelo
    else -> Etiquetas.laranja
}

/** Tela inicial: igual à aba Matérias do celular (CR em destaque, resumo, cards com anel de média). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Materias(banco: BancoPc, abrirDisciplina: (Long) -> Unit, editar: (id: Long, semestre: Long) -> Unit, abrir: (String) -> Unit) {
    val escopo = rememberCoroutineScope()
    var novoSemestre by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var simular by remember { mutableStateOf(false) }
    var verResumo by remember { mutableStateOf(false) }
    var escolhido by remember { mutableStateOf<Long?>(null) }
    val semestres by banco.semestres().todos().collectAsState(initial = emptyList())
    val todas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val sem = semestres.firstOrNull { it.id == escolhido } ?: semestres.firstOrNull { it.atual } ?: semestres.firstOrNull()
    val avaliacoes by remember(sem?.id) { sem?.id?.let { banco.avaliacoes().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val aulas by remember(sem?.id) { sem?.id?.let { banco.frequencia().aulasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val categorias by remember(sem?.id) { sem?.id?.let { banco.categorias().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val extras by remember(sem?.id) { sem?.id?.let { banco.categorias().extrasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())

    // Mesma regra do celular: reprovação por falta sem nota conta 0.
    val tentativas = todas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
        .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) }
    val cr = MotorCR.calcular(tentativas)
    val ativas = todas.filter { it.semestreId == sem?.id && !it.arquivada }.sortedBy { it.nome }
    val agora = LocalDateTime.now()
    val resultados = ativas.associate { d -> d.id to MotorNotas.calcular(avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, categorias, extras)) }
    val frequencias = ativas.associate { d ->
        val dela = aulas.filter { it.disciplinaId == d.id }
        d.id to if (dela.isEmpty()) null else MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, 0.8)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(340.dp),
        modifier = Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sem != null) Box {
                        OutlinedButton({ menu = true }) { Text(sem.nome + if (sem.atual) " (atual)" else ""); Icon(Icons.Filled.ArrowDropDown, null) }
                        DropdownMenu(menu, { menu = false }) {
                            semestres.forEach { s -> DropdownMenuItem({ Text(s.nome + if (s.atual) " (atual)" else "") }, { escolhido = s.id; menu = false }) }
                            HorizontalDivider()
                            DropdownMenuItem({ Text("Novo semestre…") }, { menu = false; novoSemestre = true })
                        }
                    }
                    Box(Modifier.weight(1f))
                }
                FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Atalho(Icons.Outlined.Search, "Buscar") { abrir("busca") }
                    Atalho(Icons.Outlined.AttachFile, "Anexos") { abrir("anexos") }
                    Atalho(Icons.Outlined.Summarize, "Resumo do semestre") { verResumo = true }
                    Atalho(Icons.Outlined.CalendarMonth, "Agenda de estudo") { abrir("estudo") }
                    Atalho(Icons.Outlined.EditNote, "Lançar notas") { abrir("lancar") }
                    Atalho(Icons.Outlined.Link, "Links da UFES") { abrir("links") }
                }
                TituloTela(if (ativas.size == 1) "Sua 1 matéria" else "Suas ${ativas.size} matérias", sem?.let { "Semestre ${it.nome}" })
            }
        }
        if (sem == null) item(span = { GridItemSpan(maxLineSpan) }) {
            EstadoVazio(Icons.Outlined.MenuBook, "Nenhum dado ainda. Importe o backup do celular (Ajustes › Importar) ou crie um semestre.") {
                Button({ novoSemestre = true }) { Text("Criar semestre") }
            }
        } else {
            if (sem.atual) item(span = { GridItemSpan(maxLineSpan) }) { CardHoje(banco, ativas, aulas, avaliacoes, abrirDisciplina, abrir) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val comMedia = ativas.mapNotNull { d -> resultados[d.id]?.mediaParcial?.let { d to it } }
                val peso = comMedia.sumOf { (d, _) -> d.creditos.coerceAtLeast(1) }
                val media = if (comMedia.isEmpty()) null else comMedia.sumOf { (d, m) -> m * BigDecimal(d.creditos.coerceAtLeast(1)) }.divide(BigDecimal(peso), 10, RoundingMode.HALF_UP)
                val atencao = ativas.count { d -> resultados[d.id]?.let { MotorNotas.precisaAtencao(it, d.mediaAprovacao) } == true || (frequencias[d.id]?.situacao ?: SituacaoFrequencia.OK) != SituacaoFrequencia.OK }
                val emCurso = ativas.filter { it.situacao == SituacaoDisciplina.CURSANDO && it.creditos > 0 }
                    .mapNotNull { d -> resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial }?.let { MotorCR.Tentativa(it, d.creditos) } }
                val projecao = if (emCurso.isEmpty()) null else MotorCR.calcular(tentativas + emCurso)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardCr(cr, projecao) { simular = true }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Resumo(media?.let(::formatarNota) ?: "—", "média parcial", Modifier.weight(1f), corFaixa(media))
                        Resumo("${ativas.sumOf { frequencias[it.id]?.faltasRegistradas ?: 0 }} h", "de falta", Modifier.weight(1f))
                        Resumo("$atencao", if (atencao == 1) "pede atenção" else "pedem atenção", Modifier.weight(1f), if (atencao > 0) Etiquetas.amarelo else Etiquetas.verde)
                    }
                }
            }
            if (ativas.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                EstadoVazio(Icons.Outlined.MenuBook, "Nenhuma matéria neste semestre.") { Button({ editar(0, sem.id) }) { Text("Cadastrar matéria") } }
            } else {
                val (optativas, obrigatorias) = ativas.partition { it.optativa }
                val grupos = if (optativas.isEmpty()) listOf(null to ativas) else listOf("Obrigatórias" to obrigatorias, "Optativas" to optativas)
                grupos.forEach { (titulo, lista) ->
                    if (titulo != null && lista.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "g-$titulo") { TituloSecao(titulo) }
                    items(lista, key = { it.id }) { d ->
                        CardDisciplina(d, resultados[d.id], frequencias[d.id], avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }) { abrirDisciplina(d.id) }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Row { TextButton({ editar(0, sem.id) }) { Icon(Icons.Filled.Add, null); Text(" Matéria") } } }
            }
        }
    }
    if (simular) SimuladorCr(
        cursando = ativas.filter { it.situacao == SituacaoDisciplina.CURSANDO && it.creditos > 0 },
        sugestao = { d -> resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial } },
        historico = tentativas, crAtual = cr, fechar = { simular = false },
    )
    if (verResumo && sem != null) ResumoSemestre(sem, semestres, ativas, todas, resultados, frequencias) { verResumo = false }
    if (novoSemestre) DialogoTexto("Novo semestre", listOf("Nome (ex.: 2027/1)"), { novoSemestre = false }) { (nome) -> escopo.launch { escolhido = banco.semestres().criar(nome) } }
}

@Composable
private fun Atalho(icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String, clique: () -> Unit) {
    AssistChip(clique, { Text(texto) }, leadingIcon = { Icon(icone, null, Modifier.size(18.dp)) }, shape = MaterialTheme.shapes.large)
}

@Composable
private fun Resumo(valor: String, rotulo: String, modifier: Modifier, cor: Color = MaterialTheme.colorScheme.onSurface) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp)) {
        Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = cor, maxLines = 1)
        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** CR em destaque, com a projeção (matérias em curso) menor e apagada. */
@Composable
private fun CardCr(cr: BigDecimal?, projecao: BigDecimal?, abrir: () -> Unit) {
    val base = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(base.copy(alpha = 0.34f), MaterialTheme.colorScheme.surfaceContainer))).clickable(onClick = abrir).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("CR acumulado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(crTexto(cr), style = MaterialTheme.typography.displaySmall)
            if (projecao != null) {
                val dif = cr?.let { projecao.setScale(2, RoundingMode.DOWN) - it.setScale(2, RoundingMode.DOWN) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("projeção ${crTexto(projecao)}", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    dif?.takeIf { it.signum() != 0 }?.let { d ->
                        Etiqueta((if (d.signum() > 0) "↑ +" else "↓ ") + d.toPlainString().replace('.', ','), if (d.signum() > 0) Etiquetas.verde else Etiquetas.vermelho)
                    }
                }
            }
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
                Text(listOfNotNull(d.codigo.ifBlank { null }, plural(d.creditos, "crédito"), "${d.cargaHoraria} h").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val (texto, cor) = when {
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
                if (f != null) {
                    val c = when (f.situacao) { SituacaoFrequencia.OK -> MaterialTheme.colorScheme.onSurfaceVariant; SituacaoFrequencia.ATENCAO -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.error }
                    Text("Faltas ${f.faltasRegistradas} h · Presenças ${f.horasPresente} h", color = c, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
