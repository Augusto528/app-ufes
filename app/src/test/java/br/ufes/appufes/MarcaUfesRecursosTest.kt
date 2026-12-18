package br.ufes.appufes

import android.graphics.drawable.BitmapDrawable
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Regressão da 1.1.3: o brasão em vetor gigante travava (ANR) a aba Ajustes. Brasões ficam em bitmap pequeno. */
@RunWith(RobolectricTestRunner::class)
class MarcaUfesRecursosTest {
    @Test
    fun brasoesSaoBitmapsLeves() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        listOf(R.drawable.marca_brasao_colorido, R.drawable.marca_brasao_pb).forEach {
            val d = ctx.getDrawable(it)
            assertTrue("brasão deve ser bitmap, não vetor pesado", d is BitmapDrawable)
            assertTrue((d as BitmapDrawable).bitmap.byteCount < 1_000_000)
        }
    }

    @Test
    fun vetoresDeMarcaSaoPequenos() {
        val pasta = java.io.File("src/main/res/drawable")
        pasta.listFiles { f -> f.name.startsWith("marca_") }!!.forEach {
            assertTrue("${it.name} grande demais para vetor", it.length() < 20_000)
        }
    }
}
