package br.ufes.appufes.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState

/** F11 entra na tela cheia e sai dela, voltando a janela para como estava (solta ou maximizada). */
class TelaCheia(private val janela: WindowState) {
    private var antes = WindowPlacement.Floating

    fun alternar() {
        if (janela.placement == WindowPlacement.Fullscreen) janela.placement = antes
        else { antes = janela.placement; janela.placement = WindowPlacement.Fullscreen }
    }

    /** Vale ao soltar: segurar a tecla repete o "apertou" e a janela ficaria piscando. */
    fun tecla(e: KeyEvent): Boolean {
        if (e.key != Key.F11) return false
        if (e.type == KeyEventType.KeyUp) alternar()
        return true
    }
}

/** A barra de título do Windows acompanha o claro e escuro do app, na cor do fundo da janela. */
@Composable
fun FrameWindowScope.BarraDeTitulo(claro: Boolean) {
    val fundo = MaterialTheme.colorScheme.surfaceContainerLowest
    val texto = MaterialTheme.colorScheme.onSurface
    LaunchedEffect(claro, fundo, texto) { if (JanelaWindows.windows) JanelaWindows.barraDeTitulo(window, claro, fundo, texto) }
}
