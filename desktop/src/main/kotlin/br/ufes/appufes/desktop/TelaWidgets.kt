package br.ufes.appufes.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.TelaComVoltar

const val TELA_WIDGETS = "widgets"

/** Escolher widgets: cada um como ele é, com os seus dados, e a caixa que o põe na área de trabalho. */
@Composable
fun TelaWidgets(banco: BancoPc, ligados: WidgetsLigados, acoes: AcoesWidget, voltar: () -> Unit) {
    val agora = relogioWidgets()
    val dados = dadosWidgets(banco, agora)
    var junto by remember(ligados.lista.size) { mutableStateOf(JanelaWindows.iniciaJunto) }
    TelaComVoltar("Widgets na área de trabalho", voltar) { pad ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            val largo = maxWidth >= 860.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Marque os que ficam na área de trabalho, atrás das janelas. Lá, arraste pelo título e mude o tamanho pelo canto de baixo à direita. " +
                        "Passe o mouse em cima para ver os botões: − e + (tamanho), ↗ (abrir o app), ⚙ (esta tela) e ✕ (tirar).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (JanelaWindows.podeIniciarJunto) CardApp(Modifier.clickable { junto = !junto; JanelaWindows.iniciaJunto = junto }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Abrir junto com o Windows", style = MaterialTheme.typography.titleMedium)
                            Text("O app abre na bandeja e os widgets aparecem sozinhos. Sem isso, eles só voltam quando você abrir o app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(junto, { junto = it; JanelaWindows.iniciaJunto = it })
                    }
                }
                // Colunas soltas, para um widget alto não deixar buraco ao lado de um baixo.
                val colunas = if (largo) listOf(WidgetPc.entries.filter { it.largura > 400 }, WidgetPc.entries.filter { it.largura <= 400 }) else listOf(WidgetPc.entries)
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    colunas.forEachIndexed { i, l ->
                        Column(Modifier.weight(if (i == 0) 1.4f else 1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { l.forEach { Opcao(it, it in ligados.lista, { sim -> if (sim) ligados.ligar(it) else ligados.tirar(it) }) { ConteudoWidget(it, dados, agora, acoes) } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Opcao(w: WidgetPc, ligado: Boolean, mudar: (Boolean) -> Unit, widget: @Composable () -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).fundoWidget(FUNDO_WIDGET, w.tom)) { TemaWidgets(widget) }
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { mudar(!ligado) }.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(w.titulo, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Na área de trabalho", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Checkbox(ligado, mudar)
    }
}
