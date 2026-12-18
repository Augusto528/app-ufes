package br.ufes.appufes.ui

import androidx.compose.material3.AlertDialog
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
                Sincronizador.Resultado.NADA -> if (manual) aviso = "Já está tudo sincronizado."
            }
        }.onFailure { if (manual) aviso = "Não deu para sincronizar: ${it.message ?: "sem internet?"}" }
    }

    @Composable
    fun Dialogos(@Suppress("UNUSED_PARAMETER") app: AppUfes) {
        aviso?.let { m ->
            AlertDialog(onDismissRequest = { aviso = null }, title = { Text("Sincronização") }, text = { Text(m) },
                confirmButton = { TextButton(onClick = { aviso = null }) { Text("OK") } })
        }
    }
}
