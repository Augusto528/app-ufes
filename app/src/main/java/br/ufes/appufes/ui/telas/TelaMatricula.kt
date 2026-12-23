package br.ufes.appufes.ui.telas

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.ImportadorOferta
import br.ufes.appufes.ui.AlgoErrado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aba Planejar no celular: a tela compartilhada com o PC, mais a escolha do PDF da oferta. */
@Composable
fun TelaMatricula(banco: BancoApp) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var lendo by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lendo = true
            escopo.launch {
                runCatching { withContext(Dispatchers.IO) { ImportadorOferta.salvar(banco, ImportadorOferta.lerPdf(ctx, uri), banco.ofertas().ultima().first()) } }
                    .onFailure { erro = it.message ?: "Não consegui ler este PDF." }
                lendo = false
            }
        }
    }
    if (lendo) AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text("Lendo a oferta…") }, text = { CircularProgressIndicator() })
    erro?.let { AlertDialog(onDismissRequest = { erro = null }, title = { Text("Importar oferta") }, text = { Text(it) }, confirmButton = { TextButton({ erro = null }) { Text("OK") } }) }

    val dados = remember(banco) {
        DadosPlanejar(
            banco.semestres(), banco.disciplinas(), banco.avaliacoes(), banco.categorias(), banco.historico(), banco.ofertas(), banco.extras(), GuardaCelular(ctx),
            importarOferta = { importar.launch(arrayOf("application/pdf")) }, algoErrado = { AlgoErrado(it) },
        )
    }
    TelaPlanejar(dados)
}

private class GuardaCelular(ctx: Context) : Guarda {
    private val prefs = ctx.getSharedPreferences("matricula", Context.MODE_PRIVATE)
    override fun lista(chave: String) = prefs.getStringSet(chave, emptySet())!!.toSet()
    override fun guardar(chave: String, valor: Set<String>) = prefs.edit().putStringSet(chave, valor).apply()
    override fun numero(chave: String, padrao: Int) = prefs.getInt(chave, padrao)
    override fun guardar(chave: String, valor: Int) = prefs.edit().putInt(chave, valor).apply()
}
