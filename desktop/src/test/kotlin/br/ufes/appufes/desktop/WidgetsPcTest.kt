package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import br.ufes.appufes.dominio.Widgets
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.Point
import java.awt.Rectangle
import java.time.LocalDateTime
import java.util.prefs.Preferences
import javax.swing.JFrame
import javax.swing.SwingUtilities

class WidgetsPcTest {
    private val tela = Rectangle(0, 0, 1920, 1040)
    private fun prefs() = Preferences.userRoot().node("br/ufes/appufes/teste-${System.nanoTime()}")

    @Test fun widgetNovoVaiParaADireitaSemCobrirOsOutros() {
        val postos = mutableListOf<Rectangle>()
        repeat(6) { WidgetsLigados.lugarLivre(tela, postos, 350, 300).let { postos += Rectangle(it.x, it.y, 350, 300) } }
        assertEquals(Point(1920 - 16 - 350, 16), postos[0].location)
        assertEquals(Point(postos[0].x, 16 + 300 + 14), postos[1].location)
        assertEquals("a quarta abre outra coluna", postos[0].x - 16 - 350, postos[3].x)
        assertTrue(postos.all { tela.contains(it) })
        for (i in postos.indices) for (j in 0 until i) assertFalse(postos[i].intersects(postos[j]))
        // Sem lugar nenhum, ainda aparece dentro da tela.
        assertTrue(tela.contains(WidgetsLigados.lugarLivre(tela, listOf(tela), 350, 300)))
    }

    @Test fun guardaQuaisEstaoLigadosEOndeENaoPerdeOWidgetForaDaTela() {
        val p = prefs()
        WidgetsLigados(p).apply { ligar(WidgetPc.FALTAS); ligar(WidgetPc.HOJE); ligar(WidgetPc.HOJE); guardar(WidgetPc.HOJE, Rectangle(100, 50, 330, 200), 1.2f) }
        val de = WidgetsLigados(p)
        assertEquals(listOf(WidgetPc.FALTAS, WidgetPc.HOJE), de.lista.toList())
        assertEquals(Point(100, 50) to 1.2f, de.posicao(WidgetPc.HOJE, listOf(tela)) to de.zoom(WidgetPc.HOJE))
        assertNull("o monitor em que ele estava foi desligado", de.posicao(WidgetPc.HOJE, listOf(Rectangle(1920, 0, 1920, 1080))))
        de.tirar(WidgetPc.HOJE)
        assertEquals(listOf(WidgetPc.FALTAS), WidgetsLigados(p).lista.toList())
        assertNull(WidgetsLigados(p).posicao(WidgetPc.HOJE, listOf(tela)))
        p.removeNode()
    }

    @Test fun segundoAppPedeParaOPrimeiroMostrarAJanela() {
        val dir = java.nio.file.Files.createTempDirectory("ufes").toFile()
        val um = InstanciaUnica(dir)
        assertTrue(um.assumir(mostrar = true))
        assertFalse(um.pediramParaMostrar())
        assertFalse(InstanciaUnica(dir).assumir(mostrar = false))
        assertFalse("aberto junto com o Windows não mostra a janela", um.pediramParaMostrar())
        assertFalse(InstanciaUnica(dir).assumir(mostrar = true))
        assertTrue(um.pediramParaMostrar())
        assertFalse(um.pediramParaMostrar())
        um.soltar()
        assertTrue(InstanciaUnica(dir).run { assumir(mostrar = true).also { soltar() } })
    }

    private val nada = AcoesWidget({}, {}, {})

    @Test fun todosDesenhamComDadosSemDadosEComSemestreVazio() = runBlocking {
        val agora = LocalDateTime.of(2026, 10, 14, 10, 40)
        val banco = BancoFicticio.criar(agora.toLocalDate())
        val cheio = leitorWidgets(banco).ler(agora)
        assertEquals(5, cheio.faltas.size)
        val vazio = Dados.abrir(java.io.File.createTempFile("ufes", ".db").apply { delete() })
        val semSemestre = leitorWidgets(vazio).ler(agora)
        vazio.semestres().criar("2026/2")
        val semMateria = leitorWidgets(vazio).ler(agora)
        for (w in WidgetPc.entries) for (d in listOf(cheio, semSemestre, semMateria, null)) assertTrue("${w.titulo} ficou sem conteúdo", altura(w, d, agora) > 60)
        banco.close(); vazio.close()
    }

    private fun altura(w: WidgetPc, d: Widgets.Dados?, agora: LocalDateTime): Int {
        var altura = 0
        val cena = ImageComposeScene(w.largura, 1000) { TemaWidgets { Box(Modifier.requiredWidth(w.largura.dp).onSizeChanged { altura = it.height }) { ConteudoWidget(w, d, agora, nada) } } }
        cena.render()
        cena.close()
        return altura
    }

    // ---------- só no Windows (roda no CI) ----------

    private fun noWindows() { assumeTrue(JanelaWindows.windows); assumeFalse(GraphicsEnvironment.isHeadless()) }

    /** Posição na pilha de janelas: quanto maior, mais para trás. */
    private fun ordem(h: WinDef.HWND): Int {
        var n = 0
        var i = -1
        User32.INSTANCE.EnumWindows({ outra, _ -> if (outra == h) { i = n; false } else { n++; true } }, null)
        return i
    }

    private interface Tela : StdCallLibrary { fun WindowFromPoint(p: WinDef.POINT.ByValue): WinDef.HWND? }

    /** Um ponto em que só a área de trabalho aparece, sem nenhuma janela por cima. */
    private fun pontoLivre(): Point? {
        val u = Native.load("user32", Tela::class.java)
        val t = java.awt.Toolkit.getDefaultToolkit().screenSize
        val pontos = (20 until t.width - 20 step 40).flatMap { x -> (20 until t.height - 80 step 40).map { y -> Point(x, y) } }
        return pontos.firstOrNull { p ->
            val nome = CharArray(64)
            User32.INSTANCE.GetClassName(User32.INSTANCE.GetAncestor(u.WindowFromPoint(WinDef.POINT.ByValue(p.x, p.y)), WinUser.GA_ROOT), nome, nome.size)
            Native.toString(nome) in setOf("Progman", "WorkerW")
        }
    }

    @Test fun janelaPresaFicaAtrasDasOutrasMesmoQuandoTentamTrazerParaFrente() {
        noWindows()
        fun janela(x: Int, cor: Color, preparar: JFrame.() -> Unit = {}) = JFrame().apply { isUndecorated = true; contentPane.background = cor; setBounds(x, 100, 300, 200); preparar(); isVisible = true }
        lateinit var widget: JFrame
        lateinit var outra: JFrame
        SwingUtilities.invokeAndWait {
            outra = janela(150, Color.BLUE)
            widget = janela(100, Color.RED) { focusableWindowState = false }
            JanelaWindows.prender(widget)
            JanelaWindows.vidro(widget)
        }
        val h = JanelaWindows.endereco(widget)
        val o = JanelaWindows.endereco(outra)
        fun atras(quando: String) = assertTrue("$quando: widget ${ordem(h)}, outra ${ordem(o)}", ordem(h) > ordem(o))
        atras("ao abrir")
        SwingUtilities.invokeAndWait { widget.toFront(); widget.setLocation(120, 110) }
        Thread.sleep(300)
        atras("toFront")
        User32.INSTANCE.SetWindowPos(h, WinDef.HWND(com.sun.jna.Pointer.NULL), 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or WinUser.SWP_NOACTIVATE)
        Thread.sleep(300)
        atras("SetWindowPos")
        // Um clique de verdade. Só no CI: no computador de alguém, clicaria no que estivesse na frente.
        // O terminal do CI abre cada vez num lugar: o widget vai para um pedaço livre da área de trabalho.
        val livre = if (System.getenv("CI") != null) pontoLivre() else null
        if (livre != null) {
            var cliques = 0
            SwingUtilities.invokeAndWait {
                widget.addMouseListener(object : java.awt.event.MouseAdapter() { override fun mousePressed(e: java.awt.event.MouseEvent) { cliques++ } })
                widget.setLocation(livre.x - 10, livre.y - 10)
            }
            Thread.sleep(700)
            java.awt.Robot().apply {
                mouseMove(livre.x, livre.y); delay(600)
                mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK); delay(60); mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK)
            }
            for (i in 1..50) if (cliques == 0) Thread.sleep(100) // o Windows entrega o clique quando pode
            atras("clique")
            assertEquals("o clique tem de chegar ao widget", 1, cliques)
            SwingUtilities.invokeAndWait { widget.setLocation(120, 110) }
        }
        assertEquals("mover continua funcionando", Point(120, 110), widget.location)
        assertTrue(JanelaWindows.existe(h))
        SwingUtilities.invokeAndWait { widget.dispose(); outra.dispose() }
        Thread.sleep(300)
        assertFalse(JanelaWindows.existe(h))
    }

    @Test fun widgetsAbremNaAreaDeTrabalhoComOTamanhoDoConteudo() {
        assumeFalse(GraphicsEnvironment.isHeadless())
        val banco = runBlocking { BancoFicticio.criar(java.time.LocalDate.now()) }
        val p = prefs()
        val ligados = WidgetsLigados(p).apply { lista += listOf(WidgetPc.HOJE, WidgetPc.NOTAS, WidgetPc.FALTAS) }
        var janelas = emptyList<Rectangle>()
        fun abertas() = java.awt.Window.getWindows().filter { it.isVisible && (it as? java.awt.Frame)?.title.orEmpty().startsWith("UFES · ") }
        application(exitProcessOnExit = false) {
            WidgetsNaAreaDeTrabalho(ligados, banco, nada)
            LaunchedEffect(Unit) {
                withTimeoutOrNull(30_000) { while (abertas().size < 3 || abertas().any { it.x < -10_000 }) delay(200) }
                delay(1_500)
                janelas = abertas().map { it.bounds }
                ligados.lista.clear()
                delay(300)
                exitApplication()
            }
        }
        assertEquals(3, janelas.size)
        assertTrue("$janelas", janelas.all { it.x >= 0 && it.y >= 0 && it.height in 80..600 })
        assertEquals(setOf(330, 350), janelas.map { it.width }.toSet())
        assertFalse("$janelas", janelas[0].intersects(janelas[1]) || janelas[1].intersects(janelas[2]) || janelas[0].intersects(janelas[2]))
        banco.close(); p.removeNode()
    }
}
