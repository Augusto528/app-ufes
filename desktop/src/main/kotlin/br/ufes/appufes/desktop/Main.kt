package br.ufes.appufes.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.MotorCR
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode

private val VERDE = Color(0xFF2FD46B)
private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes")

/** Ícone verde: o desenho do Material é preto e some na barra de tarefas escura. */
private class Tingido(val p: Painter, val cor: Color) : Painter() {
    override val intrinsicSize get() = p.intrinsicSize
    override fun DrawScope.onDraw() = with(p) { draw(size, colorFilter = ColorFilter.tint(cor)) }
}

fun main() = application {
    var banco by remember { mutableStateOf(Dados.abrir()) }
    var claro by remember { mutableStateOf(prefs.getBoolean("tema_claro", false)) }
    var visivel by remember { mutableStateOf(true) }
    var resumo by remember { mutableStateOf(emptyList<String>()) }
    val bandeja = rememberTrayState()
    // Atualiza o resumo a cada minuto (próxima aula muda com o relógio).
    LaunchedEffect(banco) { while (true) { resumo = runCatching { resumoBandeja(banco) }.getOrDefault(resumo); delay(60_000) } }
    fun sair() { banco.close(); exitApplication() }
    Tray(
        icon = Tingido(rememberVectorPainter(Icons.Outlined.School), VERDE), state = bandeja,
        tooltip = "UFES" + resumo.firstOrNull()?.let { "\n$it" }.orEmpty(),
        onAction = { visivel = true },
        menu = {
            resumo.forEach { Item(it, enabled = false, onClick = {}) }
            Separator()
            Item("Abrir", onClick = { visivel = true })
            Item("Sair", onClick = ::sair)
        },
    )
    Window(
        onCloseRequest = {
            // Fechar a janela deixa o app na bandeja, como o widget no celular; "Sair" no menu do ícone fecha de vez.
            visivel = false
            if (!prefs.getBoolean("avisou_bandeja", false)) {
                bandeja.sendNotification(Notification("UFES continua na bandeja", "Clique no ícone para abrir. Para fechar de vez, use Sair no menu do ícone."))
                prefs.putBoolean("avisou_bandeja", true)
            }
        },
        visible = visivel,
        // O instalador (jpackage) informa a versão; "-D" = desktop, o celular usa "-A".
        title = "UFES ${System.getProperty("jpackage.app-version") ?: "dev"}-D", state = rememberWindowState(width = 1200.dp, height = 800.dp),
    ) {
        MaterialTheme(colorScheme = if (claro) lightColorScheme(primary = Color(0xFF1B8F4A)) else darkColorScheme(primary = VERDE)) {
            Surface(Modifier.fillMaxSize()) {
                App(banco, claro, { claro = it; prefs.putBoolean("tema_claro", it) }) { banco = it }
            }
        }
    }
}

@Composable
private fun FrameWindowScope.App(banco: BancoPc, claro: Boolean, mudarTema: (Boolean) -> Unit, trocarBanco: (BancoPc) -> Unit) {
    var aba by remember { mutableStateOf(0) }
    var materiaAberta by remember { mutableStateOf<Long?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var importando by remember { mutableStateOf(false) }
    var drive by remember { mutableStateOf(false) }
    var conectado by remember { mutableStateOf(Google.conectado) }
    var situacaoSync by remember { mutableStateOf(SyncPc.ultimaVez) }
    suspend fun sincronizar() {
        val (novo, _) = SyncPc.sincronizar(banco)
        situacaoSync = SyncPc.ultimaVez
        if (novo !== banco) trocarBanco(novo)
    }
    // Sincroniza sozinho a cada minuto com a conta conectada; recomeça quando o banco é trocado.
    LaunchedEffect(banco, conectado) {
        while (conectado) {
            runCatching { sincronizar() }.onFailure { situacaoSync = "erro: ${it.message?.take(120)}"; conectado = Google.conectado }
            delay(60_000)
        }
    }
    if (drive) DialogoDrive(conectado, situacaoSync, { conectado = it; if (!it) situacaoSync = null }, { sincronizar() }) { drive = false }
    if (importando) Importar(window, banco, { importando = false }, { aviso = it }, trocarBanco)
    Row(Modifier.fillMaxSize()) {
        NavigationRail {
            NavigationRailItem(aba == 0, { aba = 0 }, { Icon(Icons.Outlined.GridView, null) }, label = { Text("Matérias") })
            NavigationRailItem(aba == 1, { aba = 1 }, { Icon(Icons.Outlined.School, null) }, label = { Text("Curso") })
            NavigationRailItem(aba == 3, { aba = 3 }, { Icon(Icons.Outlined.CalendarMonth, null) }, label = { Text("Matrícula") })
            NavigationRailItem(aba == 2, { aba = 2 }, { Icon(Icons.Outlined.EmojiEvents, null) }, label = { Text("Horas") })
            NavigationRailItem(aba == 4, { aba = 4 }, { Icon(Icons.Outlined.Link, null) }, label = { Text("Links") })
            NavigationRailItem(drive, { drive = true }, { Icon(if (conectado) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff, null) }, label = { Text("Drive") })
            NavigationRailItem(importando, { importando = true }, { Icon(Icons.Outlined.FileOpen, null) }, label = { Text("Importar") })
            NavigationRailItem(false, { mudarTema(!claro) }, { Icon(if (claro) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null) },
                label = { Text(if (claro) "Escuro" else "Claro") })
        }
        Column(Modifier.fillMaxSize()) {
            aviso?.let { Row(Modifier.padding(12.dp)) { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f)); TextButton({ aviso = null }) { Text("Ok") } } }
            when (aba) {
                0 -> materiaAberta?.let { TelaDisciplina(banco, it) { materiaAberta = null } } ?: Materias(banco) { materiaAberta = it }
                1 -> Matriz(banco)
                2 -> Horas(banco)
                4 -> Links()
                else -> TelaMatricula(banco)
            }
        }
    }
}

fun nota(v: BigDecimal?) = v?.setScale(2, RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',') ?: "—"

@Composable
private fun Materias(banco: BancoPc, abrir: (Long) -> Unit) {
    val escopo = rememberCoroutineScope()
    var novoSemestre by remember { mutableStateOf(false) }
    var novaMateria by remember { mutableStateOf(false) }
    val semestres by banco.semestres().todos().collectAsState(initial = emptyList())
    val todas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    var escolhido by remember { mutableStateOf<Long?>(null) }
    val sem = semestres.firstOrNull { it.id == escolhido } ?: semestres.firstOrNull { it.atual } ?: semestres.firstOrNull()
    // Mesma regra do celular (TelaMaterias): reprovação por falta sem nota conta 0.
    val cr = MotorCR.calcular(todas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
        .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) })
    LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Matérias", style = MaterialTheme.typography.headlineLarge)
            Text("CR ${nota(cr)}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            if (semestres.isEmpty()) Text("Nenhum dado ainda. No celular, salve um backup (Ajustes › Backup) e use Importar aqui ao lado.",
                modifier = Modifier.padding(top = 12.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                semestres.forEach { s -> FilterChip(s.id == sem?.id, { escolhido = s.id }, { Text(s.nome) }) }
                TextButton({ novoSemestre = true }) { Text("+ Semestre") }
                if (sem != null) TextButton({ novaMateria = true }) { Text("+ Matéria") }
            }
        }
        items(todas.filter { it.semestreId == sem?.id && !it.arquivada }.sortedBy { it.nome }, key = { it.id }) { d ->
            Box(Modifier.clickable { abrir(d.id) }) { CardMateria(d) }
        }
    }
    if (novoSemestre) DialogoTexto("Novo semestre", listOf("Nome (ex.: 2027/1)"), { novoSemestre = false }) { (nome) ->
        escopo.launch { escolhido = banco.semestres().criar(nome) }
    }
    if (novaMateria && sem != null) DialogoTexto("Nova matéria em ${sem.nome}", listOf("Nome", "Código (ex.: ELE15934)", "Créditos", "Carga horária (h)"), { novaMateria = false }) { (nome, codigo, cr, ch) ->
        // Se estiver na matriz do curso, completa créditos e horas como no celular.
        val m = CatalogoCurso.buscar(codigo.ifBlank { null }, nome)
        escopo.launch {
            banco.disciplinas().inserir(Disciplina(semestreId = sem.id, nome = m?.nome ?: nome.trim(), codigo = codigo.trim().uppercase().ifBlank { m?.codigo ?: "" },
                creditos = cr.toIntOrNull() ?: m?.creditos ?: 0, cargaHoraria = ch.toIntOrNull() ?: m?.cargaHoraria ?: 0, optativa = m?.optativa ?: false))
        }
    }
}

/** Diálogo com alguns campos de texto; o primeiro é obrigatório. */
@Composable
fun DialogoTexto(titulo: String, rotulos: List<String>, fechar: () -> Unit, ok: (List<String>) -> Unit) {
    val valores = remember { androidx.compose.runtime.mutableStateListOf(*Array(rotulos.size) { "" }) }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rotulos.forEachIndexed { i, r -> OutlinedTextField(valores[i], { valores[i] = it }, label = { Text(r) }, singleLine = true) }
            }
        },
        confirmButton = { TextButton(enabled = valores[0].isNotBlank(), onClick = { ok(valores.map { it.trim() }); fechar() }) { Text("Salvar") } },
        dismissButton = { TextButton(fechar) { Text("Cancelar") } },
    )
}

@Composable
private fun CardMateria(d: Disciplina) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(d.nome, style = MaterialTheme.typography.titleMedium)
                Text(listOf(d.codigo, "${d.creditos} créditos", d.professor).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(nota(d.notaFinal), style = MaterialTheme.typography.titleLarge)
                Text(d.situacao.rotulo, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Matriz(banco: BancoPc) {
    val c = CatalogoCurso.atual
    var optativas by remember { mutableStateOf(false) }
    val lista = c.itens.filter { it.optativa == optativas }.sortedWith(compareBy({ it.periodo ?: 99 }, { it.nome }))
    val (concluidas, cursando) = situacaoAtual(banco)
    val p = CatalogoCurso.progresso(concluidas, cursando)
    LazyColumn(
        Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(),
        contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(c.curso, style = MaterialTheme.typography.headlineLarge)
            Text("${c.campus} · PPC ${c.ppc}", style = MaterialTheme.typography.bodyMedium)
            Text("${p.obrigatoriasFeitas} de ${p.obrigatoriasTotal} obrigatórias · ${p.creditosOptativosFeitos} créditos de optativas", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!optativas, { optativas = false }, { Text("Obrigatórias") })
                FilterChip(optativas, { optativas = true }, { Text("Optativas") })
            }
        }
        items(lista, key = { it.nome }) { d ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val (acesso, faltam) = CatalogoCurso.acesso(d, concluidas, cursando)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(d.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        val (rotulo, cor) = when {
                            d.nome in concluidas -> "Cursada" to MaterialTheme.colorScheme.primary
                            d.nome in cursando -> "Cursando" to Color(0xFFFFD54F)
                            acesso == CatalogoCurso.Acesso.PODE -> "Pode fazer" to MaterialTheme.colorScheme.primary
                            acesso == CatalogoCurso.Acesso.APOS_SEMESTRE -> "Próximo período" to Color(0xFF4FC3F7)
                            else -> "Travada" to Color(0xFFFF6B6B)
                        }
                        Text(rotulo, color = cor, style = MaterialTheme.typography.labelLarge)
                    }
                    if (faltam.isNotEmpty() && d.nome !in concluidas) Text("Falta: " + faltam.joinToString(", "), color = Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                    Text(listOfNotNull(d.periodo?.let { "${it}º período" }, d.codigo, "${d.creditos} créditos", "${d.cargaHoraria} h").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                    if (d.preRequisitos.isNotEmpty()) Text("Pré-requisitos: " + d.preRequisitos.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    if (d.siglasLinhas.isNotEmpty()) Text(d.siglasLinhas.joinToString(", ") { c.linhas[it] ?: it }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
