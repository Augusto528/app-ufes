package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.GraphicsEnvironment
import java.awt.Insets
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.KeyEvent

class JanelaPrincipalTest {
    @Test fun corNaOrdemDoWindows() = assertEquals(0x332211, JanelaWindows.corDoWindows(Color(0xFF112233)))

    // ---------- só no Windows (roda no CI) ----------

    private fun noWindows() { assumeTrue(JanelaWindows.windows); assumeFalse(GraphicsEnvironment.isHeadless()) }
    private fun hex(cor: Int) = "%06x".format(cor and 0xFFFFFF)

    @Test fun barraSegueOTema() {
        noWindows()
        var claro by mutableStateOf(false)
        val barras = mutableListOf<Pair<String, String>>() // cor esperada e cor na tela
        application(exitProcessOnExit = false) {
            val janela = remember { WindowState(position = WindowPosition(100.dp, 100.dp), width = 600.dp, height = 400.dp) }
            Window(onCloseRequest = {}, state = janela, title = "Teste", alwaysOnTop = true) {
                TemaPc(claro) {
                    BarraDeTitulo(claro)
                    val fundo = MaterialTheme.colorScheme.surfaceContainerLowest
                    Surface(Modifier.fillMaxSize()) {}
                    LaunchedEffect(claro) {
                        delay(2_000)
                        // No meio da barra, longe do título e dos botões.
                        barras += hex(fundo.toArgb()) to hex(Robot().getPixelColor(window.x + window.width / 2, window.y + window.insets.top / 2).rgb)
                        if (claro) exitApplication() else claro = true
                    }
                }
            }
        }
        assertEquals("barra no escuro e no claro", 2, barras.size)
        barras.forEach { (esperada, naTela) -> assertEquals(esperada, naTela) }
    }

    /** O que se vê e o que o Java acha da janela. */
    private data class Foto(val limites: Rectangle, val bordas: Insets, val maximizada: Boolean, val cantos: Set<String>)

    @Test fun f11CobreOMonitorSemBarraNemBordasEVoltaComoEstava() {
        noWindows()
        for (inicial in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
            val fotos = mutableListOf<Foto>()
            var monitor = Rectangle()
            application(exitProcessOnExit = false) {
                val janela = remember { WindowState(placement = inicial, position = WindowPosition(100.dp, 100.dp), width = 600.dp, height = 400.dp) }
                val telaCheia = remember { TelaCheia(janela) }
                Window(onCloseRequest = {}, state = janela, title = "Teste", onPreviewKeyEvent = telaCheia::tecla) {
                    AplicarTelaCheia(telaCheia)
                    Box(Modifier.fillMaxSize().background(Color.Magenta))
                    LaunchedEffect(Unit) {
                        window.toFront()
                        delay(2_000)
                        monitor = window.graphicsConfiguration.bounds
                        // Beiradas do monitor: em cima ficaria a barra de título; embaixo, a barra de tarefas.
                        fun fotografar() {
                            val tela = Robot().createScreenCapture(monitor)
                            val xs = listOf(0, 40, tela.width / 2, tela.width - 40, tela.width - 1)
                            val ys = listOf(0, 15, tela.height / 2, tela.height - 15, tela.height - 1)
                            fotos += Foto(window.bounds, window.insets, janela.placement == WindowPlacement.Maximized, xs.flatMap { x -> ys.map { y -> hex(tela.getRGB(x, y)) } }.toSet())
                        }
                        fotografar()
                        repeat(2) {
                            listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED).forEach {
                                val alvo = window.mostRecentFocusOwner ?: window
                                alvo.dispatchEvent(KeyEvent(alvo, it, System.currentTimeMillis(), 0, KeyEvent.VK_F11, KeyEvent.CHAR_UNDEFINED))
                            }
                            delay(1_500)
                            fotografar()
                        }
                        exitApplication()
                    }
                }
            }
            val (antes, cheia, depois) = fotos
            assertEquals("$inicial: cobre o monitor", monitor, cheia.limites)
            assertEquals("$inicial: sem barra de título nem bordas", Insets(0, 0, 0, 0), cheia.bordas)
            assertEquals("$inicial: só o conteúdo aparece", setOf("ff00ff"), cheia.cantos)
            assertEquals("$inicial: volta ao tamanho e lugar", antes.limites, depois.limites)
            assertEquals("$inicial: volta com a barra e as bordas", antes.bordas, depois.bordas)
            assertEquals(inicial == WindowPlacement.Maximized, depois.maximizada)
        }
    }
}
