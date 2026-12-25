package br.ufes.appufes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import br.ufes.appufes.ui.telas.Icones

/** Todas as abas, na ordem da telinha "Mais". As quatro primeiras ficam fixas na barra. */
enum class Destino(val rota: String, val rotulo: String, val icone: ImageVector, val curto: String = rotulo) {
    MATERIAS("materias", "Matérias", Icones.Materias),
    FALTAS("faltas", "Faltas", Icones.Faltas),
    PLANEJAR("optativas", "Planejar", Icones.Planejar), // rotas "optativas" e "curso" mantidas: podem ser a aba inicial salva nos Ajustes
    CALENDARIOS("curso", "Calendários", Icones.Calendarios),
    CARGA("carga", "Carga horária", Icones.Carga),
    ATIVIDADES("atividades", "Atividades", Icones.Atividades),
    SIMULAR("simular", "Simular", Icones.Simular),
    DESEMPENHO("desempenho", "Desempenho", Icones.Desempenho),
    ANEXOS("anexos", "Anexos", Icones.Anexos),
    ESTUDO("estudo", "Agenda de estudo", Icones.Calendarios, "Agenda"),
    PROFESSORES("professores", "Professores", Icones.Professores),
    LINKS("links", "Links da UFES", Icones.Links),
    AJUSTES("ajustes", "Ajustes", Icones.Ajustes);

    companion object { val fixos = entries.take(4) }
}

/** Barra de baixo (celular): quatro abas e "Mais", que mostra a aba aberta quando ela não é uma das quatro. */
@Composable
fun BarraAbas(atual: Destino?, abrir: (Destino) -> Unit, mais: () -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets).padding(horizontal = 2.dp, vertical = 7.dp)) {
            Abas(atual, abrir, mais, Modifier.weight(1f))
        }
    }
}

/** As mesmas abas em pé, na lateral, para tablets. */
@Composable
fun TrilhoAbas(atual: Destino?, abrir: (Destino) -> Unit, mais: () -> Unit) {
    Column(
        Modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).windowInsetsPadding(NavigationRailDefaults.windowInsets)
            .width(92.dp).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { Abas(atual, abrir, mais, Modifier.fillMaxWidth()) }
}

@Composable
private fun Abas(atual: Destino?, abrir: (Destino) -> Unit, mais: () -> Unit, modifier: Modifier) {
    val outra = atual?.takeIf { it !in Destino.fixos }
    Destino.fixos.forEach { d -> BotaoAba(d.icone, d.curto, atual == d, modifier) { abrir(d) } }
    BotaoAba(outra?.icone ?: Icones.Mais, outra?.curto ?: "Mais", outra != null, modifier, mais)
}

@Composable
private fun BotaoAba(icone: ImageVector, rotulo: String, ativa: Boolean, modifier: Modifier, clique: () -> Unit) {
    val destaque = MaterialTheme.colorScheme.primary
    val cor = if (ativa) destaque else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(MaterialTheme.shapes.medium).selectable(ativa, role = Role.Tab, onClick = clique),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(52.dp, 28.dp).clip(CircleShape).background(if (ativa) destaque.copy(alpha = 0.15f) else androidx.compose.ui.graphics.Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(icone, null, Modifier.size(22.dp), tint = cor)
        }
        // Tela estreita: letra um pouco menor, para "Desempenho" e "Carga horária" caberem inteiros.
        val estreita = LocalConfiguration.current.screenWidthDp < 400
        val estilo = MaterialTheme.typography.labelSmall.let { if (estreita) it.copy(fontSize = 10.sp, letterSpacing = (-0.02).em) else it }
        Text(rotulo, style = estilo, fontWeight = FontWeight.Bold, color = cor, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** Telinha do botão "Mais": todas as abas, três por linha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolhaAbas(atual: Destino?, fechar: () -> Unit, abrir: (Destino) -> Unit) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(
        fechar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        dragHandle = { Box(Modifier.padding(vertical = 10.dp).size(40.dp, 4.dp).clip(CircleShape).background(c.surfaceContainerHighest)) },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Destino.entries.chunked(3).forEach { linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    linha.forEach { d ->
                        val ativa = d == atual
                        Column(
                            Modifier.weight(1f).heightIn(min = 78.dp).clip(RoundedCornerShape(16.dp)).background(if (ativa) c.primary.copy(alpha = 0.15f) else c.surfaceContainer)
                                .selectable(ativa, role = Role.Tab) { abrir(d) }.padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        ) {
                            Icon(d.icone, null, Modifier.size(22.dp), tint = if (ativa) c.primary else c.onSurface)
                            Text(d.rotulo, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (ativa) c.primary else c.onSurface, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
