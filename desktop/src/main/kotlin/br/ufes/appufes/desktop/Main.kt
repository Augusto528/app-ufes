package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.toComposeImageBitmap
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

private val VERDE = Color(0xFF1ED760)
private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes")

/** Ícone verde: o desenho do Material é preto e some na barra de tarefas escura. */
private class Tingido(val p: Painter, val cor: Color) : Painter() {
    override val intrinsicSize get() = p.intrinsicSize
    override fun DrawScope.onDraw() = with(p) { draw(size, colorFilter = ColorFilter.tint(cor)) }
}

fun main() = application {
    val brasao = remember { androidx.compose.ui.res.useResource("icone.png") { androidx.compose.ui.graphics.painter.BitmapPainter(javax.imageio.ImageIO.read(it).toComposeImageBitmap()) } }
    var banco by remember { mutableStateOf(Dados.run { limpar(); abrir() }) }
    var claro by remember { mutableStateOf(prefs.getBoolean("tema_claro", false)) }
    var visivel by remember { mutableStateOf(true) }
    var resumo by remember { mutableStateOf(emptyList<String>()) }
    val bandeja = rememberTrayState()
    // Atualiza o resumo a cada minuto (próxima aula muda com o relógio).
    LaunchedEffect(banco) { while (true) { resumo = runCatching { resumoBandeja(banco) }.getOrDefault(resumo); delay(60_000) } }
    fun sair() { banco.close(); exitApplication() }
    Tray(
        icon = brasao, state = bandeja,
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
        visible = visivel, icon = brasao,
        // O instalador (jpackage) informa a versão; "-D" = desktop, o celular usa "-A".
        title = "UFES ${System.getProperty("jpackage.app-version") ?: "dev"}-D", state = rememberWindowState(width = 1200.dp, height = 800.dp),
    ) {
        TemaPc(claro) {
            Surface(Modifier.fillMaxSize()) {
                App(brasao, banco, claro, { claro = it; prefs.putBoolean("tema_claro", it) }) { banco = it }
            }
        }
    }
}

@Composable
private fun FrameWindowScope.App(brasao: Painter, banco: BancoPc, claro: Boolean, mudarTema: (Boolean) -> Unit, trocarBanco: (BancoPc) -> Unit) {
    var aba by remember { mutableStateOf(Aba.MATERIAS) }
    var materiaAberta by remember { mutableStateOf<Long?>(null) }
    var tela by remember { mutableStateOf<String?>(null) }
    var editando by remember { mutableStateOf<Pair<Long, Long>?>(null) }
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
        // Mesmas abas do celular o resto fica em Ajustes, como lá.
        NavigationRail(
            Modifier.width(96.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            header = { Spacer(Modifier.height(16.dp)); androidx.compose.foundation.Image(brasao, null, Modifier.size(44.dp)); Spacer(Modifier.height(8.dp)) },
        ) {
            Spacer(Modifier.height(8.dp))
            Aba.entries.filter { it != Aba.LINKS }.forEach { a ->
                NavigationRailItem(
                    aba == a, { aba = a; materiaAberta = null; tela = null; editando = null }, { Icon(a.icone, null) },
                    Modifier.padding(vertical = 4.dp), label = { Text(a.rotulo, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
        Column(Modifier.fillMaxSize()) {
            aviso?.let {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer).padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Text(it, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)); TextButton({ aviso = null }) { Text("Ok") } }
            }
            when (aba) {
                Aba.MATERIAS -> when {
                    tela == "estudo" -> TelaEstudo(banco) { tela = null }
                    tela == "lancar" -> TelaLancarNotas(banco, { materiaAberta = it; tela = null }) { tela = null }
                    tela == "links" -> Links { tela = null }
                    tela == "anexos" -> TelaAnexos(banco) { tela = null }
                    tela == "busca" -> TelaBusca(banco, { materiaAberta = it; tela = null }) { tela = null }
                    editando != null -> editando!!.let { (id, sem) -> TelaEditarDisciplina(banco, id, sem, { editando = null }, { editando = null; materiaAberta = null }) }
                    materiaAberta != null -> TelaDisciplina(banco, materiaAberta!!, { editando = materiaAberta!! to 0L }) { materiaAberta = null }
                    else -> Materias(banco, { materiaAberta = it }, { id, sem -> editando = id to sem }) { tela = it }
                }
                Aba.FALTAS -> TelaFaltas(banco) { materiaAberta = it; aba = Aba.MATERIAS }
                Aba.MATRICULA -> TelaMatricula(banco)
                Aba.CURSO -> Curso(banco)
                Aba.LINKS -> Links { aba = Aba.AJUSTES }
                Aba.AJUSTES -> Ajustes(claro, mudarTema, conectado, { drive = true }, { importando = true }) { aba = Aba.LINKS }
            }
        }
    }
}

enum class Aba(val rotulo: String, val icone: ImageVector) {
    MATERIAS("Matérias", Icons.Outlined.GridView),
    FALTAS("Faltas", Icons.Outlined.EventAvailable),
    MATRICULA("Matrícula", Icons.Outlined.EditCalendar),
    CURSO("Curso", Icons.Outlined.School),
    AJUSTES("Ajustes", Icons.Outlined.Tune),
    LINKS("Links", Icons.Outlined.Link),
}

fun nota(v: BigDecimal?) = v?.setScale(2, RoundingMode.HALF_UP)?.toPlainString()?.replace('.', ',') ?: "—"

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
