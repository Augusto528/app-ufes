package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.ui.telas.AvisosVistos
import br.ufes.appufes.ui.telas.PainelAvisos
import br.ufes.appufes.ui.telas.TelaFaltas
import br.ufes.appufes.ui.telas.TelaCalendarios
import br.ufes.appufes.ui.telas.TelaCarga
import br.ufes.appufes.ui.telas.PedidoPlanejar
import br.ufes.appufes.ui.telas.TelaSimular
import br.ufes.appufes.ui.telas.TelaDesempenho
import br.ufes.appufes.ui.telas.DadosMateria
import br.ufes.appufes.ui.telas.TelaDaMateria
import br.ufes.appufes.ui.telas.TelaLinks
import br.ufes.appufes.ui.telas.TelaProfessores
import java.math.BigDecimal
import java.math.RoundingMode

private val VERDE = Color(0xFF1ED760)
private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes")

/** Ícone verde: o desenho do Material é preto e some na barra de tarefas escura. */
private class Tingido(val p: Painter, val cor: Color) : Painter() {
    override val intrinsicSize get() = p.intrinsicSize
    override fun DrawScope.onDraw() = with(p) { draw(size, colorFilter = ColorFilter.tint(cor)) }
}

fun main(args: Array<String>) {
    val soBandeja = NA_BANDEJA in args
    val instancia = InstanciaUnica()
    if (instancia.assumir(mostrar = !soBandeja)) aplicativo(soBandeja, instancia)
}

private fun aplicativo(soBandeja: Boolean, instancia: InstanciaUnica) = application {
    val brasao = remember { androidx.compose.ui.res.useResource("icone.png") { androidx.compose.ui.graphics.painter.BitmapPainter(javax.imageio.ImageIO.read(it).toComposeImageBitmap()) } }
    var banco by remember { mutableStateOf(Dados.run { limpar(); abrir() }) }
    var claro by remember { mutableStateOf(prefs.getBoolean("tema_claro", false)) }
    var visivel by remember { mutableStateOf(!soBandeja) }
    var pedido by remember { mutableStateOf<PedidoPc?>(null) }
    var naFrente by remember { mutableStateOf(0) }
    val janela = rememberWindowState(width = 1200.dp, height = 800.dp)
    val telaCheia = remember { TelaCheia(janela) }
    val ligados = remember { WidgetsLigados() }
    val escopo = rememberCoroutineScope()
    fun mostrar(p: PedidoPc? = null) { pedido = p ?: pedido; visivel = true; janela.isMinimized = false; naFrente++ }
    var resumo by remember { mutableStateOf(emptyList<String>()) }
    val bandeja = rememberTrayState()
    // Atualiza o resumo a cada minuto (próxima aula muda com o relógio).
    LaunchedEffect(banco) { while (true) { resumo = runCatching { resumoBandeja(banco) }.getOrDefault(resumo); delay(60_000) } }
    LaunchedEffect(Unit) { while (true) { if (instancia.pediramParaMostrar()) mostrar(); delay(500) } }
    fun sair() { instancia.soltar(); banco.close(); exitApplication() }
    val acoes = remember(banco) {
        AcoesWidget(
            abrir = ::mostrar, faltarHoje = { sim -> escopo.launch { runCatching { leitorWidgets(banco).faltarHoje(java.time.LocalDate.now(), sim) } } },
            site = { url -> runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) } },
        )
    }
    WidgetsNaAreaDeTrabalho(ligados, banco, acoes)
    Tray(
        icon = brasao, state = bandeja,
        tooltip = "UFES" + resumo.firstOrNull()?.let { "\n$it" }.orEmpty(),
        onAction = { mostrar() },
        menu = {
            resumo.forEach { Item(it, enabled = false, onClick = {}) }
            Separator()
            Item("Abrir", onClick = { mostrar() })
            Item("Widgets na área de trabalho…", onClick = { mostrar(PedidoPc(Aba.AJUSTES, tela = TELA_WIDGETS)) })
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
        title = "UFES ${System.getProperty("jpackage.app-version") ?: "dev"}-D", state = janela,
        onPreviewKeyEvent = telaCheia::tecla,
    ) {
        LaunchedEffect(naFrente) { if (naFrente > 0) window.toFront() }
        AplicarTelaCheia(telaCheia)
        TemaPc(claro) {
            BarraDeTitulo(claro)
            Surface(Modifier.fillMaxSize()) {
                App(brasao, banco, claro, { claro = it; prefs.putBoolean("tema_claro", it) }, ligados, acoes, pedido, { pedido = null }) { banco = it }
                Atualizacao.Dialogo(::sair)
            }
        }
    }
}

@Composable
private fun FrameWindowScope.App(brasao: Painter, banco: BancoPc, claro: Boolean, mudarTema: (Boolean) -> Unit, ligados: WidgetsLigados, acoes: AcoesWidget, pedido: PedidoPc?, atendido: () -> Unit, trocarBanco: (BancoPc) -> Unit) {
    var aba by remember { mutableStateOf(Aba.MATERIAS) }
    var materiaAberta by remember { mutableStateOf<Long?>(null) }
    var tela by remember { mutableStateOf<String?>(null) }
    var editando by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var semestreEscolhido by remember(banco) { mutableStateOf<Long?>(null) }
    var novoSemestre by remember { mutableStateOf(false) }
    var verAvisos by remember { mutableStateOf(false) }
    var verResumo by remember { mutableStateOf(false) }
    var simular by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    var importando by remember { mutableStateOf(false) }
    var drive by remember { mutableStateOf(false) }
    var conectado by remember { mutableStateOf(Google.conectado) }
    var situacaoSync by remember { mutableStateOf(SyncPc.ultimaVez) }
    var perguntarSync by remember { mutableStateOf(false) }
    suspend fun sincronizar(escolha: SyncPc.Escolha? = null) {
        val (novo, r) = SyncPc.sincronizar(banco, escolha = escolha)
        if (r == SyncPc.PERGUNTAR) { perguntarSync = true; return }
        situacaoSync = SyncPc.ultimaVez
        if (novo !== banco) trocarBanco(novo)
    }
    if (perguntarSync) androidx.compose.material3.AlertDialog(
        onDismissRequest = {}, title = { androidx.compose.material3.Text("Dados no Drive e neste PC") },
        text = { androidx.compose.material3.Text("O Drive já tem uma cópia e este PC também tem dados. Qual vale? A outra fica guardada em %APPDATA%\\UFES.") },
        confirmButton = { androidx.compose.material3.TextButton({ perguntarSync = false; escopo.launch { runCatching { sincronizar(SyncPc.Escolha.USAR_DRIVE) }.onFailure { situacaoSync = "erro: ${it.message?.take(120)}" } } }) { androidx.compose.material3.Text("Usar a cópia do Drive") } },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                androidx.compose.material3.TextButton({ perguntarSync = false; escopo.launch { runCatching { sincronizar(SyncPc.Escolha.MANTER_ESTE) }.onFailure { situacaoSync = "erro: ${it.message?.take(120)}" } } }) { androidx.compose.material3.Text("Manter este PC") }
                androidx.compose.material3.TextButton({ perguntarSync = false; Google.desconectar(); SyncPc.esquecer(); conectado = false }) { androidx.compose.material3.Text("Decidir depois") }
            }
        },
    )
    // Sincroniza sozinho a cada minuto com a conta conectada; recomeça quando o banco é trocado.
    LaunchedEffect(banco, conectado) {
        while (conectado) {
            runCatching { sincronizar() }.onFailure { situacaoSync = "erro: ${it.message?.take(120)}"; conectado = Google.conectado }
            delay(60_000)
        }
    }
    if (drive) DialogoDrive(conectado, situacaoSync, { conectado = it; if (!it) situacaoSync = null }, { sincronizar() }) { drive = false }
    if (importando) Importar(window, banco, { importando = false }, trocarBanco)
    fun irPara(a: Aba) { aba = a; materiaAberta = null; tela = null; editando = null }
    val inicio = { irPara(Aba.MATERIAS) }
    fun abrirMateria(id: Long) { irPara(Aba.MATERIAS); materiaAberta = id }
    fun abrirTela(qual: String) = when (qual) {
        "estudo" -> irPara(Aba.ESTUDO)
        "resumo" -> verResumo = true
        "curso" -> irPara(Aba.CALENDARIOS)
        else -> { irPara(Aba.MATERIAS); tela = qual }
    }
    LaunchedEffect(pedido) { pedido?.let { irPara(it.aba); materiaAberta = it.materia; tela = it.tela; atendido() } }
    val painel = painelPc(banco, semestreEscolhido)
    val avisos = painel.avisos(::abrirMateria, ::abrirTela)
    if (verAvisos) PainelAvisos(avisos, painel.agora.toLocalDate(), null, {}, { verAvisos = false })
    if (simular) SimuladorCr(
        cursando = painel.ativas.filter { it.situacao == SituacaoDisciplina.CURSANDO && it.creditos > 0 },
        sugestao = { d -> painel.resultados[d.id]?.let { it.notaFinal ?: it.mediaParcial } },
        historico = painel.tentativas, crAtual = painel.numeros.cr, fechar = { simular = false },
    )
    if (verResumo) painel.semestre?.let { s -> ResumoSemestre(s, painel.semestres, painel.ativas, painel.todas, painel.resultados, painel.frequencias) { verResumo = false } }
    if (novoSemestre) DialogoTexto("Novo semestre", listOf("Nome (ex.: 2027/1)"), { novoSemestre = false }) { (nome) -> escopo.launch { semestreEscolhido = banco.semestres().criar(nome) } }
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lateral(brasao, aba, conectado, situacaoSync, painel, AvisosVistos.novos(avisos).size, { drive = true }, { verAvisos = true },
            { semestreEscolhido = it }, { novoSemestre = true }, { simular = true }, ::abrirMateria, ::irPara)
        Column(Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.background)) {
            if (tela == TELA_WIDGETS) TelaWidgets(banco, ligados, acoes) { tela = null }
            else when (aba) {
                Aba.MATERIAS -> when {
                    tela == "lancar" -> TelaLancarNotas(banco, { materiaAberta = it; tela = null }) { tela = null }
                    tela == "busca" -> TelaBusca(banco, { materiaAberta = it; tela = null }) { tela = null }
                    editando != null -> editando!!.let { (id, sem) -> TelaEditarDisciplina(banco, id, sem, { editando = null }, { editando = null; materiaAberta = null }) }
                    materiaAberta != null -> TelaDaMateria(
                        remember(banco) { DadosMateria(banco.disciplinas(), banco.semestres(), banco.avaliacoes(), banco.categorias(), banco.frequencia(), banco.planos(), banco.extras()) },
                        materiaAberta!!, 0.8, { editando = materiaAberta!! to 0L }, { materiaAberta = null }, anexos = { AnexosDaMateria(banco, it.id) },
                        porTipo = prefs.getBoolean("avaliacoes_por_tipo", false), guardarPorTipo = { prefs.putBoolean("avaliacoes_por_tipo", it) },
                    )
                    else -> Materias(banco, painel, { novoSemestre = true }, { materiaAberta = it }, { id, sem -> editando = id to sem }, ::abrirTela)
                }
                Aba.FALTAS -> {
                    val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/feriados_auto")
                    TelaFaltas(
                        banco.semestres(), banco.disciplinas(), banco.frequencia(), 0.8,
                        feriadosJaEntraram = { prefs.getBoolean(it, false) }, guardarFeriados = { prefs.putBoolean(it, true) }, abrirDisciplina = ::abrirMateria,
                    )
                }
                Aba.PLANEJAR -> TelaMatricula(banco) { escolherArquivo(window, "Oferta de Disciplinas por Curso (PDF)", ".pdf") }
                Aba.CALENDARIOS -> TelaCalendarios()
                Aba.CARGA -> TelaCarga(
                    banco.disciplinas(), banco.historico(), banco.extras(), importarHistorico = { importando = true },
                    abrirOptativas = { PedidoPlanejar.optativas = true; irPara(Aba.PLANEJAR) }, abrirAtividades = { irPara(Aba.ATIVIDADES) },
                )
                Aba.ATIVIDADES -> Horas(banco)
                Aba.SIMULAR -> {
                    val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/metas")
                    TelaSimular(banco.disciplinas(), banco.historico(), banco.extras(), prefs.get("meta_cr", "")) { prefs.put("meta_cr", it) }
                }
                Aba.DESEMPENHO -> TelaDesempenho(
                    banco.semestres(), banco.disciplinas(), banco.avaliacoes(), banco.categorias(), boletim = { BotaoBoletim(banco) }, simular = { irPara(Aba.SIMULAR) },
                )
                Aba.ANEXOS -> TelaAnexos(banco, inicio)
                Aba.ESTUDO -> TelaEstudo(banco, inicio)
                Aba.PROFESSORES -> TelaProfessores(
                    banco.semestres(), banco.disciplinas(), banco.ofertas(), banco.professores(), prefs.get("ordem_professores", null), { prefs.put("ordem_professores", it) },
                    escreverNoGmail = { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI("https://mail.google.com/mail/?view=cm&fs=1&to=" + java.net.URLEncoder.encode(it, "UTF-8"))) } },
                    exportar = salvarProfessores(),
                )
                Aba.LINKS -> TelaLinks(inicio)
                Aba.AJUSTES -> Ajustes(banco, claro, mudarTema, conectado, { drive = true }, { tela = TELA_WIDGETS }) { importando = true }
            }
        }
    }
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
