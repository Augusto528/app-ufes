package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.KeyEvent

class JanelaPrincipalTest {
    @Test fun corNaOrdemDoWindows() = assertEquals(0x332211, JanelaWindows.corDoWindows(Color(0xFF112233)))

    @Test fun telaCheiaVoltaParaComoEstava() {
        for (antes in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
            val janela = WindowState(placement = antes)
            val telaCheia = TelaCheia(janela)
            telaCheia.alternar()
            assertEquals(WindowPlacement.Fullscreen, janela.placement)
            telaCheia.alternar()
            assertEquals(antes, janela.placement)
        }
    }

    // ---------- só no Windows (roda no CI) ----------

    @Test fun barraSegueOTemaEF11AlternaATelaCheia() {
        assumeTrue(JanelaWindows.windows); assumeFalse(GraphicsEnvironment.isHeadless())
        var claro by mutableStateOf(false)
        val barras = mutableListOf<Pair<Int, Int>>() // cor esperada e cor na tela
        val limites = mutableListOf<Rectangle>()
        val lugares = mutableListOf<WindowPlacement>()
        var monitor = Rectangle()
        application(exitProcessOnExit = false) {
            val janela = remember { WindowState(position = WindowPosition(100.dp, 100.dp), width = 600.dp, height = 400.dp) }
            val telaCheia = remember { TelaCheia(janela) }
            Window(onCloseRequest = {}, state = janela, title = "Teste", alwaysOnTop = true, onPreviewKeyEvent = telaCheia::tecla) {
                TemaPc(claro) {
                    BarraDeTitulo(claro)
                    val fundo = MaterialTheme.colorScheme.surfaceContainerLowest
                    Surface(Modifier.fillMaxSize()) {}
                    LaunchedEffect(claro) {
                        delay(2_000)
                        // No meio da barra, longe do título e dos botões.
                        val cor = Robot().getPixelColor(window.x + window.width / 2, window.y + window.insets.top / 2)
                        barras += (fundo.toArgb() and 0xFFFFFF) to (cor.rgb and 0xFFFFFF)
                        if (!claro) { claro = true; return@LaunchedEffect }
                        monitor = window.graphicsConfiguration.bounds
                        fun anotar() { limites += window.bounds; lugares += janela.placement }
                        fun f11() = listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED).forEach {
                            val alvo = window.mostRecentFocusOwner ?: window
                            alvo.dispatchEvent(KeyEvent(alvo, it, System.currentTimeMillis(), 0, KeyEvent.VK_F11, KeyEvent.CHAR_UNDEFINED))
                        }
                        anotar()
                        repeat(2) { f11(); delay(1_500); anotar() }
                        exitApplication()
                    }
                }
            }
        }
        assertEquals("barra no escuro e no claro", 2, barras.size)
        println("barras: ${barras.map { (a, b) -> "%06x/%06x".format(a, b) }}; limites: $limites; monitor: $monitor")
        barras.forEach { (esperada, naTela) -> assertEquals("%06x".format(esperada), "%06x".format(naTela)) }
        assertEquals(listOf(WindowPlacement.Floating, WindowPlacement.Fullscreen, WindowPlacement.Floating), lugares)
        assertTrue("a tela cheia cobre o monitor: ${limites[1]} em $monitor", limites[1].contains(monitor))
        assertEquals("volta ao tamanho e lugar de antes", limites[0], limites[2])
    }
}
