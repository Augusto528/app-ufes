package br.ufes.appufes.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.application
import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JFrame
import javax.swing.SwingUtilities

/** RASCUNHO: temporário. */
class DiagnosticoTest {
    interface U : com.sun.jna.win32.StdCallLibrary { fun WindowFromPoint(p: WinDef.POINT.ByValue): WinDef.HWND? }
    private val u by lazy { Native.load("user32", U::class.java) }
    private fun em(x: Int, y: Int): String {
        val h = u.WindowFromPoint(WinDef.POINT.ByValue(x, y)) ?: return "nada"
        val c = CharArray(200); User32.INSTANCE.GetClassName(h, c, 200)
        val t = CharArray(200); User32.INSTANCE.GetWindowText(h, t, 200)
        return "$h ${Native.toString(c)} '${Native.toString(t)}'"
    }
    private fun foto(n: String) {
        val o = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(Robot().createScreenCapture(Rectangle(java.awt.Toolkit.getDefaultToolkit().screenSize)), "png", o)
        java.util.Base64.getEncoder().encodeToString(o.toByteArray()).chunked(4000).forEach { println("FOTO$n:$it") }
    }
    private fun clicar(x: Int, y: Int) = Robot().run { mouseMove(x, y); delay(600); mousePress(InputEvent.BUTTON1_DOWN_MASK); delay(60); mouseRelease(InputEvent.BUTTON1_DOWN_MASK); delay(600) }

    @Test fun cliques() {
        assumeTrue(JanelaWindows.windows)
        for (modo in listOf("simples", "preso", "preso+vidro", "vidro")) {
            var n = 0; var ouviu = 0
            lateinit var f: JFrame
            SwingUtilities.invokeAndWait {
                f = JFrame("D $modo").apply {
                    isUndecorated = true; contentPane.background = Color.RED; setBounds(0, 300, 300, 200)
                    if (modo != "simples") focusableWindowState = false
                    addMouseListener(object : MouseAdapter() { override fun mousePressed(e: MouseEvent) { n++ } override fun mouseEntered(e: MouseEvent) { ouviu++ } })
                    isVisible = true
                }
                if ("preso" in modo) JanelaWindows.prender(f)
                if ("vidro" in modo) JanelaWindows.vidro(f)
            }
            Thread.sleep(700)
            val h = JanelaWindows.endereco(f)
            println("DIAG $modo hwnd=$h ex=${Integer.toHexString(User32.INSTANCE.GetWindowLong(h, WinUser.GWL_EXSTYLE))} lugar=${f.bounds} em(20,400)=${em(20, 400)}")
            clicar(20, 400)
            println("DIAG $modo cliques=$n entrou=$ouviu mouse=${java.awt.MouseInfo.getPointerInfo().location} depois=${em(20, 400)}")
            if (modo == "preso") foto("A")
            SwingUtilities.invokeAndWait { f.dispose() }
            Thread.sleep(300)
        }
    }

    @Test fun widgetDeVerdade() {
        assumeTrue(JanelaWindows.windows)
        val banco = runBlocking { BancoFicticio.criar(java.time.LocalDate.now()) }
        val p = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/teste-${System.nanoTime()}")
        val ligados = WidgetsLigados(p).apply { lista += WidgetPc.HOJE }
        application(exitProcessOnExit = false) {
            WidgetsNaAreaDeTrabalho(ligados, banco, AcoesWidget({ println("DIAG abrir $it") }, {}, {}))
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    delay(6_000)
                    val f = java.awt.Window.getWindows().first { it.isVisible && (it as? java.awt.Frame)?.title.orEmpty().startsWith("UFES · ") }
                    val b = f.bounds
                    val h = JanelaWindows.endereco(f)
                    println("DIAG widget hwnd=$h ex=${Integer.toHexString(User32.INSTANCE.GetWindowLong(h, WinUser.GWL_EXSTYLE))} $b em=${em(b.x + b.width - 83, b.y + 23)}")
                    clicar(b.x + b.width - 83, b.y + 23)
                    foto("B")
                    Robot().run {
                        mouseMove(b.x + 60, b.y + 23); delay(400); mousePress(InputEvent.BUTTON1_DOWN_MASK)
                        for (i in 1..10) { mouseMove(b.x + 60 - i * 10, b.y + 23 - i); delay(40) }
                        mouseRelease(InputEvent.BUTTON1_DOWN_MASK); delay(400)
                    }
                    println("DIAG arrastou ${f.bounds}")
                }
                ligados.lista.clear(); delay(300); exitApplication()
            }
        }
        banco.close(); p.removeNode()
    }
}
