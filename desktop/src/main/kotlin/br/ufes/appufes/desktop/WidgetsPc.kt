package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import br.ufes.appufes.dominio.Widgets
import br.ufes.appufes.ui.telas.DadosWidgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import java.awt.Cursor
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.time.LocalDateTime
import java.util.prefs.Preferences
import kotlin.math.ceil
import kotlin.math.roundToInt

/** O que um widget ou a bandeja pede para o app abrir. */
data class PedidoPc(val aba: Aba = Aba.MATERIAS, val materia: Long? = null, val tela: String? = null)

/** Os widgets que estão na área de trabalho, com a posição e o tamanho de cada um guardados. */
class WidgetsLigados(private val prefs: Preferences = Preferences.userRoot().node("br/ufes/appufes/widgets")) {
    val lista = mutableStateListOf<WidgetPc>().apply { addAll(prefs.get("ligados", "").split(',').mapNotNull { n -> WidgetPc.entries.firstOrNull { it.name == n } }) }

    /** Onde cada um está agora, para o próximo não cair em cima. */
    private val ocupados = mutableMapOf<WidgetPc, Rectangle>()

    private fun gravar() = prefs.put("ligados", lista.joinToString(",") { it.name })

    fun ligar(w: WidgetPc) {
        if (w in lista) return
        lista += w
        gravar()
        // O primeiro widget já deixa o app abrindo com o Windows, senão eles somem ao reiniciar. Dá para desligar na mesma tela.
        if (!prefs.getBoolean("ja_teve", false)) { prefs.putBoolean("ja_teve", true); JanelaWindows.iniciaJunto = true }
    }

    fun tirar(w: WidgetPc) {
        lista -= w
        ocupados -= w
        gravar()
        listOf("x", "y", "zoom").forEach { prefs.remove("${it}_${w.name}") }
    }

    fun zoom(w: WidgetPc): Float = prefs.getFloat("zoom_${w.name}", 1f).coerceIn(ZOOM)

    /** A posição guardada, se ainda cair em algum monitor. */
    fun posicao(w: WidgetPc, monitores: List<Rectangle>): Point? {
        if (prefs.get("x_${w.name}", null) == null) return null
        val p = Point(prefs.getInt("x_${w.name}", 0), prefs.getInt("y_${w.name}", 0))
        val titulo = Rectangle(p.x, p.y, (w.largura * zoom(w)).toInt(), 40) // o pedaço que dá para arrastar
        return p.takeIf { monitores.any { m -> m.intersection(titulo).let { it.width >= 60 && it.height >= 20 } } }
    }

    fun guardar(w: WidgetPc, r: Rectangle, zoom: Float) {
        ocupados[w] = Rectangle(r)
        prefs.putInt("x_${w.name}", r.x)
        prefs.putInt("y_${w.name}", r.y)
        prefs.putFloat("zoom_${w.name}", zoom)
    }

    fun ocupar(w: WidgetPc, r: Rectangle) { ocupados[w] = Rectangle(r) }

    fun lugarPara(w: WidgetPc, largura: Int, altura: Int, tela: Rectangle): Point = lugarLivre(tela, (ocupados - w).values, largura, altura)

    companion object {
        val ZOOM = 0.55f..1.6f

        /** Empilha do lado direito da tela, de cima para baixo, e abre coluna nova à esquerda quando enche. */
        fun lugarLivre(tela: Rectangle, ocupados: Collection<Rectangle>, largura: Int, altura: Int): Point {
            val m = 16
            val xs = (listOf(tela.x + tela.width - m - largura) + ocupados.map { it.x - m - largura }).distinct().sortedDescending()
            val ys = (listOf(tela.y + m) + ocupados.map { it.y + it.height + 14 }).distinct().sorted()
            for (x in xs) for (y in ys) {
                val r = Rectangle(x, y, largura, altura)
                if (tela.contains(r) && ocupados.none { it.intersects(r) }) return Point(x, y)
            }
            return Point(maxOf(tela.x, tela.x + tela.width - m - largura), tela.y + m) // tela cheia: no canto, por cima
        }
    }
}

private val TABELAS = arrayOf("semestre", "disciplina", "avaliacao", "horario", "aula", "feriado", "categoria", "ponto_extra")

/** O relógio dos widgets: muda no começo de cada minuto. */
@Composable
fun relogioWidgets(): LocalDateTime {
    var agora by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(60_050 - System.currentTimeMillis() % 60_000); agora = LocalDateTime.now() } }
    return agora
}

fun leitorWidgets(b: BancoPc) = DadosWidgets(b.semestres(), b.disciplinas(), b.avaliacoes(), b.categorias(), b.frequencia())

/** O que os widgets mostram, relido quando algo muda no banco e a cada minuto. */
@Composable
fun dadosWidgets(banco: BancoPc, agora: LocalDateTime): Widgets.Dados? {
    var dados by remember { mutableStateOf<Widgets.Dados?>(null) }
    suspend fun ler() { dados = runCatching { leitorWidgets(banco).ler(LocalDateTime.now()) }.getOrDefault(dados) }
    LaunchedEffect(banco) { runCatching { banco.invalidationTracker.createFlow(*TABELAS).conflate().collect { ler() } } }
    LaunchedEffect(agora) { ler() }
    return dados
}

/** As janelas dos widgets ligados. */
@Composable
fun WidgetsNaAreaDeTrabalho(ligados: WidgetsLigados, banco: BancoPc, acoes: AcoesWidget) {
    if (ligados.lista.isEmpty()) return
    val agora = relogioWidgets()
    val dados = dadosWidgets(banco, agora)
    // Espera os dados: com eles o widget já nasce da altura certa e o próximo não cai em cima. Se o banco falhar, abre assim mesmo.
    var demorou by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(5_000); demorou = true }
    if (dados == null && !demorou) return
    ligados.lista.forEach { w -> key(w) { JanelaWidget(w, ligados, dados, agora, acoes) } }
}

private fun monitores(): List<Rectangle> = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds }
private val FORA_DA_TELA = Point(-20_000, -20_000)

@Composable
private fun JanelaWidget(w: WidgetPc, ligados: WidgetsLigados, dados: Widgets.Dados?, agora: LocalDateTime, acoes: AcoesWidget) {
    var zoom by remember { mutableStateOf(ligados.zoom(w)) }
    var vidro by remember { mutableStateOf(false) }
    var recriar by remember { mutableStateOf(0) }
    key(recriar) {
        // Altura só se conhece depois de desenhar: até lá a janela fica fora da tela.
        var colocada by remember { mutableStateOf(false) }
        Window(
            visible = true,
            create = {
                ComposeWindow().apply {
                    title = "UFES · ${w.titulo}"
                    isUndecorated = true
                    isTransparent = true
                    type = java.awt.Window.Type.UTILITY // fora da barra de tarefas e do Alt+Tab
                    focusableWindowState = false // clicar não tira o foco de onde você está
                    isResizable = false
                    setSize(ceil(w.largura * zoom).toInt(), 300)
                    location = FORA_DA_TELA
                }
            },
            dispose = { it.dispose() },
        ) {
            LaunchedEffect(Unit) {
                if (!JanelaWindows.windows) return@LaunchedEffect
                val h = runCatching { JanelaWindows.prender(window); vidro = JanelaWindows.vidro(window); JanelaWindows.endereco(window) }.getOrNull() ?: return@LaunchedEffect
                // Se o Explorer reiniciar, o Windows fecha as janelas presas a ele: abre o widget de novo.
                while (JanelaWindows.existe(h)) delay(10_000)
                delay(5_000)
                recriar++
            }
            fun guardar() = ligados.guardar(w, window.bounds, zoom)
            fun mudarZoom(z: Float) {
                val novo = ((z * 100).roundToInt() / 100f).coerceIn(WidgetsLigados.ZOOM)
                if (novo == zoom) return
                window.setSize(ceil(w.largura * novo).toInt(), (window.height * novo / zoom).roundToInt()) // a altura certa vem ao redesenhar
                zoom = novo
            }
            /** Ao crescer pelo botão, não deixa a ponta (onde ficam os botões) sair do monitor. */
            fun caber() {
                val m = window.graphicsConfiguration.bounds
                window.setLocation(window.x.coerceIn(m.x, maxOf(m.x, m.x + m.width - window.width)), window.y.coerceIn(m.y, maxOf(m.y, m.y + m.height - window.height)))
            }
            val passagem = remember { MutableInteractionSource() }
            val mouse by passagem.collectIsHoveredAsState()
            val densidade = LocalDensity.current
            TemaWidgets {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).fundoWidget(FUNDO_WIDGET.copy(alpha = if (vidro) 0.72f else 0.94f), w.tom).hoverable(passagem)) {
                    // O tamanho muda tudo junto: textos, números e espaços.
                    CompositionLocalProvider(LocalDensity provides Density(densidade.density * zoom, densidade.fontScale)) {
                        Box(
                            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredWidth(w.largura.dp).onSizeChanged { s ->
                                val altura = ceil(s.height / densidade.density).toInt()
                                window.setSize(ceil(w.largura * zoom).toInt(), altura)
                                if (!colocada) {
                                    colocada = true
                                    window.location = ligados.posicao(w, monitores())
                                        ?: ligados.lugarPara(w, window.width, altura, GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds)
                                    guardar()
                                } else ligados.ocupar(w, window.bounds)
                            },
                        ) {
                            ConteudoWidget(
                                w, dados, agora, acoes, mostrarLado = !mouse,
                                cabecalho = Modifier.arrastar({ window.location }, { janela0, dx, dy -> window.setLocation(janela0.x + dx, janela0.y + dy) }, ::guardar),
                            )
                        }
                        if (mouse) {
                            Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Controle(Icons.Outlined.Remove, "Diminuir") { mudarZoom(zoom * 0.9f); caber(); guardar() }
                                Controle(Icons.Outlined.Add, "Aumentar") { mudarZoom(zoom * 1.1f); caber(); guardar() }
                                Controle(Icons.Outlined.ArrowOutward, "Abrir o app") { acoes.abrir(w.destino) }
                                Controle(Icons.Outlined.Settings, "Escolher widgets") { acoes.abrir(PedidoPc(Aba.AJUSTES, tela = TELA_WIDGETS)) }
                                Controle(Icons.Outlined.Close, "Tirar da área de trabalho") { ligados.tirar(w) }
                            }
                        }
                    }
                    // Sempre aqui, mesmo invisível: se sumisse quando o mouse sai do widget, o arraste pararia no meio.
                    // E fora do tamanho do widget: mudar a densidade também pararia.
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(2.dp).size(22.dp).pointerHoverIcon(PointerIcon(Cursor(Cursor.SE_RESIZE_CURSOR)))
                            .semantics { contentDescription = "Arraste para mudar o tamanho" }.alpha(if (mouse) 1f else 0f)
                            .drawBehind {
                                fun risco(a: Float) = drawLine(Color(Widgets.APAGADO), Offset((5 + a).dp.toPx(), 16.dp.toPx()), Offset(16.dp.toPx(), (5 + a).dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
                                risco(1f); risco(6f)
                            }
                            .arrastar({ window.width to zoom }, { (largura0, zoom0), dx, dy -> mudarZoom(zoom0 * (largura0 + dx + dy * 0.6f) / largura0) }, ::guardar),
                    )
                }
            }
        }
    }
}

private fun PointerEvent.naTela(): Point = awtEventOrNull?.locationOnScreen ?: MouseInfo.getPointerInfo().location

/** Arrastar medindo o mouse na tela, porque a própria janela muda de lugar ou de tamanho embaixo dele. */
private fun <T> Modifier.arrastar(inicio: () -> T, mover: (T, Int, Int) -> Unit, fim: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown()
        val mouse0 = currentEvent.naTela()
        val de = inicio()
        var moveu = false
        try {
            do {
                val evento = awaitPointerEvent()
                val mouse = evento.naTela()
                if (mouse != mouse0) moveu = true
                if (moveu) mover(de, mouse.x - mouse0.x, mouse.y - mouse0.y)
            } while (evento.changes.any { it.pressed })
        } finally { if (moveu) fim() }
    }
}

@Composable
private fun Controle(icone: ImageVector, descricao: String, clique: () -> Unit) = Box(
    Modifier.size(26.dp).clip(CircleShape).background(Color(0xFF33333D)).clickable(onClick = clique).semantics { contentDescription = descricao }, contentAlignment = Alignment.Center,
) { Icon(icone, null, Modifier.size(15.dp), tint = Color(Widgets.TEXTO)) }
