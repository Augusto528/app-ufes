package br.ufes.appufes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.ufes.appufes.ui.telas.IconeRedondo
import br.ufes.appufes.ui.telas.fundoTela
import kotlinx.coroutines.launch

private data class Pagina(val icone: ImageVector, val titulo: String, val texto: String)

private val PAGINAS = listOf(
    Pagina(Icons.Outlined.School, "Bem-vindo", "Notas, faltas, CR e o curso inteiro num lugar só, funcionando sem internet. Em 5 telas você vê o básico."),
    Pagina(Icons.Outlined.GridView, "Matérias", "Comece importando o PDF do horário (botão Importar PDF) ou do histórico (menu ⋮). Toque numa matéria para lançar notas e avaliações."),
    Pagina(Icons.Outlined.Insights, "CR e \"E se…\"", "O card do CR mostra o real e a projeção. Toque nele para simular notas. Na matéria, a aba Notas diz quanto você precisa no que falta."),
    Pagina(Icons.Outlined.EventAvailable, "Faltas", "Marque só quando faltar: aula sem marcação conta como presença. \"Faltei hoje\" marca o dia inteiro. A barra mostra quanto do limite você já usou."),
    Pagina(Icons.Outlined.StarOutline, "Planejar e o curso", "Planejar monta o horário do próximo semestre pela oferta e mostra obrigatórias e optativas que você já pode cursar. Calendários tem as datas da UFES. Em Mais ficam carga horária, atividades, simulação, desempenho, anexos, agenda de estudo, links e ajustes."),
    Pagina(Icons.Outlined.Tune, "Ajustes", "Sincronize com o Drive, ponha provas na Agenda, configure o widget exporte o boletim e mude tema, cor e tamanho do texto. Fica no botão Mais. O tutorial pode ser revisto lá."),
)

/** Tutorial da primeira abertura. "Pular" fica sempre visível. */
@Composable
fun Tutorial(fechar: () -> Unit) {
    val estado = rememberPagerState { PAGINAS.size }
    val escopo = rememberCoroutineScope()
    Dialog(onDismissRequest = fechar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).safeDrawingPadding()) {
            HorizontalPager(estado, Modifier.fillMaxSize()) { i ->
                val p = PAGINAS[i]
                Column(
                    Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconeRedondo(p.icone, MaterialTheme.colorScheme.primary, 96)
                    Text(p.titulo, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 24.dp), textAlign = TextAlign.Center)
                    Text(p.texto, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp).widthIn(max = 420.dp))
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PAGINAS.indices.forEach { i ->
                        Box(Modifier.size(if (i == estado.currentPage) 10.dp else 8.dp).clip(CircleShape)
                            .background(if (i == estado.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
                val ultima = estado.currentPage == PAGINAS.lastIndex
                Button(onClick = { if (ultima) fechar() else escopo.launch { estado.animateScrollToPage(estado.currentPage + 1) } }, Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
                    Text(if (ultima) "Começar" else "Próximo")
                }
            }
            // Depois do pager: desenhado por cima dele, senão o pager engole o toque.
            TextButton(onClick = fechar, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) { Text("Pular") }
        } }
    }
}
