package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Conectar o Google e sincronizar com o celular pelo Drive. [sincronizar] roda uma sincronização e devolve o aviso. */
@Composable
fun DialogoDrive(conectado: Boolean, situacao: String?, mudarConexao: (Boolean) -> Unit, sincronizar: suspend () -> Unit, fechar: () -> Unit) {
    val escopo = rememberCoroutineScope()
    var ocupado by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    fun rodar(b: suspend () -> Unit) {
        ocupado = true; erro = null
        escopo.launch { runCatching { b() }.onFailure { erro = it.message ?: "Falhou." }; ocupado = false }
    }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Sincronizar com o celular") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!conectado) {
                    Text("Use a mesma conta Google do celular (no celular: Ajustes › Sincronização ligada). " +
                        "O app só acessa a pasta oculta dele no seu Drive, não vê seus arquivos.")
                    Text("Na primeira vez, os dados do celular substituem os do PC (os do PC ficam guardados em %APPDATA%\\UFES).",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Conectado. O PC confere o Drive a cada minuto enquanto o app está aberto (também na bandeja).")
                    Text("Se os dois mudaram, vale a mudança mais recente; a outra fica guardada em %APPDATA%\\UFES.", style = MaterialTheme.typography.bodySmall)
                }
                situacao?.let { Text("Última: $it", style = MaterialTheme.typography.bodySmall) }
                if (ocupado) CircularProgressIndicator()
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (conectado) OutlinedButton(enabled = !ocupado, onClick = { rodar { sincronizar() } }) { Text("Sincronizar agora") }
            }
        },
        confirmButton = {
            if (!conectado) Button(enabled = !ocupado && Google.disponivel, onClick = {
                rodar { withContext(Dispatchers.IO) { Google.conectar() }; mudarConexao(true) }
            }) { Text("Conectar com o Google") }
            else TextButton({ Google.desconectar(); SyncPc.esquecer(); mudarConexao(false) }) { Text("Desconectar") }
        },
        dismissButton = { TextButton(fechar) { Text("Fechar") } },
    )
}
