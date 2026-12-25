package br.ufes.appufes.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import br.ufes.appufes.data.Oferta
import br.ufes.appufes.ui.telas.AvisoImportacao
import br.ufes.appufes.ui.telas.DadosPlanejar
import br.ufes.appufes.ui.telas.Guarda
import br.ufes.appufes.ui.telas.ImportacaoEmAndamento
import br.ufes.appufes.ui.telas.ResultadoImportacao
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
    var resultado by remember { mutableStateOf<ResultadoImportacao?>(null) }
    if (lendo) ImportacaoEmAndamento("Lendo a oferta…")
    resultado?.let { r -> AvisoImportacao(r) { resultado = null } }
    val dados = remember(banco) {
        DadosPlanejar(
            banco.semestres(), banco.disciplinas(), banco.avaliacoes(), banco.categorias(), banco.historico(), banco.ofertas(), banco.extras(), GuardaPc,
            importarOferta = {
                escolherPdf()?.let { f ->
                    lendo = true
                    escopo.launch {
                        resultado = runCatching {
                            val o = withContext(Dispatchers.IO) { Pdf.oferta(f) }
                            Oferta.salvar(banco.ofertas(), o, banco.ofertas().ultima().first())
                            ResultadoImportacao(true, "Oferta importada: ${o.disciplinas.size} disciplinas.")
                        }.getOrElse { ResultadoImportacao.falha(it, "Não consegui ler este PDF.") }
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
