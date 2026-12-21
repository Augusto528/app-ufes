package br.ufes.appufes

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.data.Cursos
import br.ufes.appufes.ui.BoasVindas
import br.ufes.appufes.ui.theme.TemaApp
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class BoasVindasTest {
    /** As boas-vindas ficam num Dialog, onde o LocalContext não é a Activity: tocar em entrar com o Google fechava o app. */
    @Test fun entrarComGoogleNaoDerrubaOApp() {
        val app = ApplicationProvider.getApplicationContext<AppUfes>()
        Cursos.marcarPadrao(app) // vai direto para "Como você quer começar?"
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { TemaApp { BoasVindas(app) {} } }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

        val dialogo = ShadowDialog.getLatestDialog()
        assertNotNull("as boas-vindas deveriam estar abertas", dialogo)
        val botao = raizes(dialogo.window!!.decorView)
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }
            .firstOrNull { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "Já uso em outro aparelho" } }
        assertNotNull("não achei o botão", botao)
        assertTrue(botao!!.config[SemanticsActions.OnClick].action!!.invoke())
    }

    private fun raizes(v: View): List<RootForTest> =
        listOfNotNull(v as? RootForTest) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { raizes(g.getChildAt(it)) } } ?: emptyList())
}
