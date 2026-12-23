package br.ufes.appufes.desktop

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import br.ufes.appufes.data.Oferta
import br.ufes.appufes.ui.telas.DadosPlanejar
import br.ufes.appufes.ui.telas.Guarda
import br.ufes.appufes.ui.telas.TelaPlanejar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.prefs.Preferences

/** Aba Planejar no PC: a tela compartilhada com o celular, mais a escolha do PDF da oferta. */
@Composable
fun TelaMatricula(banco: BancoPc, escolherPdf: () -> java.io.File?) {
    val escopo = rememberCoroutineScope()
    var lendo by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    if (lendo) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Lendo a oferta…") }, text = { CircularProgressIndicator() })
    erro?.let { AlertDialog(onDismissRequest = { erro = null }, title = { Text("Importar oferta") }, text = { Text(it) }, confirmButton = { TextButton({ erro = null }) { Text("OK") } }) }
    val dados = remember(banco) {
        DadosPlanejar(
            banco.semestres(), banco.disciplinas(), banco.avaliacoes(), banco.categorias(), banco.historico(), banco.ofertas(), banco.extras(), GuardaPc,
            importarOferta = {
                escolherPdf()?.let { f ->
                    lendo = true
                    escopo.launch {
                        runCatching { Oferta.salvar(banco.ofertas(), withContext(Dispatchers.IO) { Pdf.oferta(f) }, banco.ofertas().ultima().first()) }
                            .onFailure { erro = it.message ?: "Não consegui ler este PDF." }
                        lendo = false
                    }
                }
            },
        )
    }
    TelaPlanejar(dados)
}

private object GuardaPc : Guarda {
    private val prefs = Preferences.userRoot().node("br/ufes/appufes/matricula")
    override fun lista(chave: String) = prefs.get(chave, "").split('|').filter { it.isNotEmpty() }.toSet()
    override fun guardar(chave: String, valor: Set<String>) = prefs.put(chave, valor.joinToString("|"))
    override fun numero(chave: String, padrao: Int) = prefs.getInt(chave, padrao)
    override fun guardar(chave: String, valor: Int) = prefs.putInt(chave, valor)
}
