package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class GradeIgualTest {
    /** Textos de uma e de várias linhas: todos do tamanho do maior, em todas as linhas da grade. */
    @Test fun todosDoMesmoTamanho() {
        val textos = listOf("curto", "um texto bem comprido ".repeat(8), "curto", "médio ".repeat(9), "curto")
        val tamanhos = mutableMapOf<Int, IntSize>()
        val lugares = mutableMapOf<Int, Pair<Int, Int>>()
        val cena = ImageComposeScene(620, 1000) {
            GradeIgual(290.dp, 14.dp) {
                textos.forEachIndexed { i, t ->
                    Column(Modifier.fillMaxSize().onGloballyPositioned { tamanhos[i] = it.size; lugares[i] = it.positionInRoot().run { x.toInt() to y.toInt() } }) { Text(t) }
                }
            }
        }
        cena.render(); cena.close()
        assertEquals(textos.size, tamanhos.size)
        assertEquals(1, tamanhos.values.toSet().size)
        val t = tamanhos.getValue(0)
        assertEquals(303, t.width)
        assertEquals(List(5) { (it % 2) * (303 + 14) to (it / 2) * (t.height + 14) }, List(5) { lugares.getValue(it) })
    }
}
