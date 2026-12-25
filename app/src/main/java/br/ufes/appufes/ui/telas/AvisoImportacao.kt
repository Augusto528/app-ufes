package br.ufes.appufes.ui.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.theme.Etiquetas

/** Como terminou uma importação: [texto] conta o que entrou ou por que não deu. */
data class ResultadoImportacao(val deuCerto: Boolean, val texto: String) {
    companion object {
        /** Falha com a mensagem do erro, ou [padrao] quando o erro não traz nenhuma. */
        fun falha(erro: Throwable, padrao: String = "Não consegui ler o arquivo.") =
            ResultadoImportacao(false, erro.message?.takeIf { it.isNotBlank() } ?: padrao)
    }
}

/** Pop-up do fim da importação, no celular e no PC. Só some quando a pessoa fecha. */
@Composable
fun AvisoImportacao(resultado: ResultadoImportacao, fechar: () -> Unit) = AlertDialog(
    onDismissRequest = fechar,
    icon = {
        if (resultado.deuCerto) Icon(Icons.Outlined.CheckCircle, null, Modifier.size(40.dp), tint = Etiquetas.verde)
        else Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(40.dp), tint = Etiquetas.vermelho)
    },
    title = { Text(if (resultado.deuCerto) "Importação concluída" else "A importação não funcionou", textAlign = TextAlign.Center) },
    text = { Text(resultado.texto, Modifier.verticalScroll(rememberScrollState())) },
    confirmButton = { TextButton(onClick = fechar) { Text("OK") } },
)

/** Pop-up enquanto o arquivo é lido ou gravado; não fecha com clique fora. */
@Composable
fun ImportacaoEmAndamento(titulo: String) = AlertDialog(
    onDismissRequest = {}, confirmButton = {}, title = { Text(titulo) },
    text = {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator()
            Text("Aguarde. Eu aviso aqui quando terminar.")
        }
    },
)
