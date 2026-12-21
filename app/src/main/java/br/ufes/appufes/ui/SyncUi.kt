package br.ufes.appufes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.Sincronizador

/** Estado e avisos da sincronização com o Drive, compartilhados entre a sincronização automática e os Ajustes. */
object SyncUi {
    var aviso by mutableStateOf<String?>(null)
    var rodando by mutableStateOf(false)
    /** Primeiro contato com o Drive num aparelho que já tem dados: espera a escolha da pessoa. */
    var perguntar by mutableStateOf(false)

    /** Sincronização automática: sem avisos e sem perguntas. */
    suspend fun automatica(app: AppUfes) {
        if (!app.sincronizador.ativo) return
        rodar(app, runCatching { ContaGoogle.tokenSilencioso(app) }.getOrNull(), manual = false)
    }

    /** [manual]: mostra o resultado mesmo quando deu certo ou falhou (sincronização automática fica quieta). */
    suspend fun rodar(app: AppUfes, token: String?, manual: Boolean, escolha: Sincronizador.Escolha? = null) {
        if (token == null) {
            if (manual) aviso = "O Google pediu para autorizar de novo. Toque em \"Conectar Google Drive\"."
            return
        }
        if (manual) rodando = true
        val r = runCatching { app.sincronizador.sincronizar(token, escolha) }
        if (manual) rodando = false
        r.onSuccess {
            when (it) {
                Sincronizador.Resultado.BAIXADO -> ContaGoogle.reiniciar(app)
                Sincronizador.Resultado.ATUALIZADO -> if (manual) aviso = "Dados do outro aparelho recebidos."
                Sincronizador.Resultado.ENVIADO -> if (manual) aviso = "Dados enviados para o Drive."
                Sincronizador.Resultado.PERGUNTAR -> perguntar = true
                Sincronizador.Resultado.NADA -> if (manual) aviso = "Já está tudo sincronizado."
            }
        }.onFailure { if (manual) aviso = "Não deu para sincronizar: ${it.message ?: "sem internet?"}" }
    }

    @Composable
    fun Dialogos(app: AppUfes) {
        val escopo = androidx.compose.runtime.rememberCoroutineScope()
        fun escolher(e: Sincronizador.Escolha) { perguntar = false; escopo.launch { rodar(app, runCatching { ContaGoogle.tokenSilencioso(app) }.getOrNull(), manual = true, escolha = e) } }
        if (perguntar) AlertDialog(
            onDismissRequest = {}, title = { Text("Dados no Drive e neste aparelho") },
            text = { Text("O Drive já tem uma cópia e este aparelho também tem dados. Qual vale? A outra fica guardada no aparelho (Ajustes > versões da sincronização).") },
            confirmButton = { TextButton(onClick = { escolher(Sincronizador.Escolha.USAR_DRIVE) }) { Text("Usar os dados do Drive") } },
            dismissButton = { Column {
                TextButton(onClick = { escolher(Sincronizador.Escolha.MANTER_ESTE) }) { Text("Manter os deste aparelho") }
                TextButton(onClick = { perguntar = false; app.sincronizador.ativo = false }) { Text("Decidir depois (desliga a sincronização)") }
            } },
        )
        aviso?.let { m ->
            AlertDialog(onDismissRequest = { aviso = null }, title = { Text("Sincronização") }, text = { Text(m) },
                confirmButton = { TextButton(onClick = { aviso = null }) { Text("OK") } })
        }
    }
}
