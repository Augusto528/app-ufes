package br.ufes.appufes.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.Cursos
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.ui.telas.IconeRedondo
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.telas.importadorDeHistorico
import kotlinx.coroutines.launch

/**
 * Primeira abertura: boas-vindas → curso e ano de entrada → como começar (dados de outro aparelho, histórico, tutorial).
 * Quem já usava o app não vê nada disso (Cursos.marcarPadrao marca tudo como feito).
 */
@Composable
fun BoasVindas(app: AppUfes, fim: () -> Unit) {
    var passo by remember { mutableStateOf(if (Cursos.escolhido(app)) 2 else 0) }
    when (passo) {
        1 -> EscolherCurso(cancelar = { passo = 0 }) { passo = 2 }
        3 -> Tutorial { passo = 2 }
        else -> Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).safeDrawingPadding()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 480.dp).fillMaxWidth().padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (passo == 0) Inicio(escolher = { passo = 1 }, pular = { Cursos.marcarPadrao(app); passo = 2 })
                    else ComoComecar(app, tutorial = { passo = 3 }, fim = { Cursos.marcarBoasVindas(app); fim() })
                }
            } }
        }
    }
}

@Composable
private fun Inicio(escolher: () -> Unit, pular: () -> Unit) {
    IconeRedondo(Icons.Outlined.School, MaterialTheme.colorScheme.primary, 96)
    Text("Bem-vindo ao UFES", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    Text(
        "Notas, faltas, CR, matrícula e o curso inteiro num lugar só, funcionando sem internet. Seus dados ficam no seu aparelho.",
        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
    )
    Button(onClick = escolher, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Escolher meu curso") }
    TextButton(onClick = pular) { Text("Pular (fica Engenharia Elétrica; dá para trocar em Ajustes)") }
}

@Composable
private fun ComoComecar(app: AppUfes, tutorial: () -> Unit, fim: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    val importar = importadorDeHistorico(app.banco) { aviso = it }
    val conectar = ContaGoogle.conectar { r ->
        r.onSuccess { token ->
            app.sincronizador.ativo = true; app.sincronizador.esquecerConta()
            aviso = "Sincronização ligada. Trazendo seus dados do Drive…"
            escopo.launch { SyncUi.rodar(app, token, manual = true); aviso = if (SyncUi.perguntar) "Escolha qual cópia vale." else if (SyncUi.aviso == null) "Pronto: seus dados do outro aparelho chegaram." else null }
        }.onFailure { aviso = "Não deu para conectar: ${it.message}" }
    }
    Text("Tudo pronto", style = MaterialTheme.typography.headlineMedium)
    Text(CatalogoCurso.atual.rotulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    Text("Como você quer começar? Pode fazer mais de um.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Opcao(Icons.Outlined.CloudSync, "Já uso em outro aparelho", "Entra com o Google e traz seus dados do Drive.") { conectar(ctx as Activity) }
    Opcao(Icons.Outlined.Description, "Importar o histórico (PDF)", "Do Portal do Aluno: preenche as matérias que você já fez.", importar)
    Opcao(Icons.Outlined.TipsAndUpdates, "Ver o tutorial", "Um minuto mostrando cada aba.", tutorial)
    aviso?.let { Text(it, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center) }
    Button(onClick = fim, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Começar a usar") }
}

@Composable
private fun Opcao(icone: ImageVector, titulo: String, texto: String, acao: () -> Unit) {
    OutlinedButton(onClick = acao, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconeRedondo(icone, MaterialTheme.colorScheme.primary, 36)
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
