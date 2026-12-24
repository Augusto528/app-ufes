package br.ufes.appufes.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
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
class ADiagnosticoTest {
    interface U : com.sun.jna.win32.StdCallLibrary { fun WindowFromPoint(p: WinDef.POINT.ByValue): WinDef.HWND? }
    private val u by lazy { Native.load("user32", U::class.java) }
    private fun nome(h: WinDef.HWND?): String {
        h ?: return "nada"
        val c = CharArray(200); User32.INSTANCE.GetClassName(h, c, 200)
        val t = CharArray(200); User32.INSTANCE.GetWindowText(h, t, 200)
        return "${h.pointer} ${Native.toString(c)} '${Native.toString(t).take(20)}'"
    }
    private fun em(x: Int, y: Int) = nome(u.WindowFromPoint(WinDef.POINT.ByValue(x, y)))
    private fun pilha(): String {
        val l = mutableListOf<String>()
        User32.INSTANCE.EnumWindows({ h, _ -> if (User32.INSTANCE.IsWindowVisible(h)) l += nome(h).substringAfter(' '); true }, null)
        return l.joinToString(" > ")
    }
    private fun foto(n: String) {
        val o = java.io.ByteArrayOutputStream()
        javax.imageio.ImageIO.write(Robot().createScreenCapture(Rectangle(java.awt.Toolkit.getDefaultToolkit().screenSize)), "png", o)
        java.util.Base64.getEncoder().encodeToString(o.toByteArray()).chunked(4000).forEach { println("FOTO$n:$it") }
    }

    @Test fun repetir() {
        assumeTrue(JanelaWindows.windows)
        var fotos = 0
        for (i in 1..24) {
            var n = 0; var entrou = 0
            lateinit var f: JFrame
            lateinit var outra: JFrame
            SwingUtilities.invokeAndWait {
                outra = JFrame("outra").apply { isUndecorated = true; contentPane.background = Color.BLUE; setBounds(150, 100, 300, 200); isVisible = true }
                f = JFrame("widget").apply {
                    isUndecorated = true; contentPane.background = Color.RED; setBounds(100, 100, 300, 200); focusableWindowState = false
                    addMouseListener(object : MouseAdapter() { override fun mousePressed(e: MouseEvent) { n++ } override fun mouseEntered(e: MouseEvent) { entrou++ } })
                    isVisible = true
                }
                JanelaWindows.prender(f); JanelaWindows.vidro(f)
            }
            val h = JanelaWindows.endereco(f)
            if (i % 2 == 0) {
                SwingUtilities.invokeAndWait { f.toFront(); f.setLocation(120, 110) }
                Thread.sleep(300)
                User32.INSTANCE.SetWindowPos(h, WinDef.HWND(com.sun.jna.Pointer.NULL), 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or WinUser.SWP_NOACTIVATE)
            }
            Thread.sleep(300)
            SwingUtilities.invokeAndWait { f.setLocation(0, 300) }
            Thread.sleep(700)
            val antes = em(20, 400)
            Robot().run { mouseMove(20, 400); delay(600); mousePress(InputEvent.BUTTON1_DOWN_MASK); delay(60); mouseRelease(InputEvent.BUTTON1_DOWN_MASK) }
            for (k in 1..20) if (n == 0) Thread.sleep(100)
            println("DIAG $i cliques=$n entrou=$entrou lugar=${f.bounds} mouse=${java.awt.MouseInfo.getPointerInfo().location} antes=$antes depois=${em(20, 400)}")
            if (n == 0 || i <= 2) println("DIAG $i pilha=${pilha()}")
            if (n == 0 && fotos++ < 2) foto("$fotos")
            SwingUtilities.invokeAndWait { f.dispose(); outra.dispose() }
            Thread.sleep(200)
        }
    }
}
