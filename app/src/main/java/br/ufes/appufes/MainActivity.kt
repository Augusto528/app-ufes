package br.ufes.appufes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import br.ufes.appufes.ui.AppRaiz
import br.ufes.appufes.ui.theme.TemaApp

class MainActivity : ComponentActivity() {
    /** Atalho vindo do widget (ver WidgetResumo.ATALHO). */
    private var atalho by androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        br.ufes.appufes.ui.Ajustes.carregar(this)
        if (savedInstanceState == null) atalho = intent?.getStringExtra(br.ufes.appufes.ui.WidgetResumo.ATALHO)
        setContent { TemaApp { AppRaiz(application as AppUfes, atalho) { atalho = null } } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(br.ufes.appufes.ui.WidgetResumo.ATALHO)?.let { atalho = it }
    }
}
