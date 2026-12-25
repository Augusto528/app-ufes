package br.ufes.appufes.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Semestre
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.ui.telas.BotaoSino
import br.ufes.appufes.ui.telas.GradeNumeros
import br.ufes.appufes.ui.telas.Icones
import br.ufes.appufes.ui.theme.Etiquetas

/** Abas do PC: as mesmas do celular, na mesma ordem, todas à vista na lateral. */
enum class Aba(val rotulo: String, val icone: ImageVector) {
    MATERIAS("Matérias", Icones.Materias),
    FALTAS("Faltas", Icones.Faltas),
    PLANEJAR("Planejar", Icones.Planejar),
    CALENDARIOS("Calendários", Icones.Calendarios),
    CARGA("Carga horária", Icones.Carga),
    ATIVIDADES("Atividades", Icones.Atividades),
    SIMULAR("Simular", Icones.Simular),
    DESEMPENHO("Desempenho", Icones.Desempenho),
    ANEXOS("Anexos", Icones.Anexos),
    ESTUDO("Agenda de estudo", Icones.Calendarios),
    PROFESSORES("Professores", Icones.Professores),
    LINKS("Links da UFES", Icones.Links),
    AJUSTES("Ajustes", Icones.Ajustes),
}

@Composable
fun Lateral(
    brasao: Painter, aba: Aba, conectado: Boolean, situacaoSync: String?, painel: PainelPc, avisosNovos: Int,
    abrirDrive: () -> Unit, abrirAvisos: () -> Unit, escolherSemestre: (Long) -> Unit, novoSemestre: () -> Unit,
    simular: () -> Unit, abrirMateria: (Long) -> Unit, abrir: (Aba) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.width(286.dp).fillMaxHeight().clip(MaterialTheme.shapes.large).background(c.background).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Conta(brasao, conectado, situacaoSync, Modifier.weight(1f), abrirDrive)
            BotaoSino(avisosNovos, abrirAvisos, c.surfaceContainer)
        }
        EscolhaSemestre(painel, escolherSemestre, novoSemestre)
        Aba.entries.forEach { a ->
            val ativa = a == aba
            val cor = if (ativa) c.onSurface else c.onSurfaceVariant
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (ativa) c.surfaceContainerHigh else Color.Transparent)
                    .selectable(ativa, role = Role.Tab) { abrir(a) }.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(a.icone, null, Modifier.size(22.dp), tint = cor)
                Text(a.rotulo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cor, maxLines = 1)
            }
        }
        if (painel.semestre != null) Box(Modifier.padding(top = 14.dp)) { GradeNumeros(painel.numeros, bloco = true, simular = simular, abrirMateria = abrirMateria) }
    }
}

@Composable
private fun EscolhaSemestre(painel: PainelPc, escolher: (Long) -> Unit, novo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var aberto by remember { mutableStateOf(false) }
    fun nome(s: Semestre) = s.nome + if (s.atual) " (atual)" else ""
    Text("SEMESTRE", Modifier.padding(top = 14.dp, bottom = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant)
    Box(Modifier.padding(bottom = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(c.surfaceContainerHigh).clickable { aberto = true }.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(painel.semestre?.let(::nome) ?: "Nenhum", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.ExpandMore, null, Modifier.size(18.dp))
        }
        DropdownMenu(aberto, { aberto = false }) {
            painel.semestres.forEach { s -> DropdownMenuItem({ Text(nome(s)) }, { escolher(s.id); aberto = false }) }
            HorizontalDivider()
            DropdownMenuItem({ Text("Novo semestre…") }, { aberto = false; novo() })
        }
    }
}

/** Conta do Drive, situação da sincronização e curso. Toque para conectar ou ver os detalhes. */
@Composable
private fun Conta(brasao: Painter, conectado: Boolean, situacaoSync: String?, modifier: Modifier, abrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val erro = situacaoSync?.startsWith("erro") == true
    val (cor, estado) = when {
        !conectado -> c.onSurfaceVariant to "Drive desconectado"
        erro -> Etiquetas.vermelho to "Falha ao sincronizar"
        situacaoSync == null -> Etiquetas.amarelo to "Sincronizando…"
        else -> Etiquetas.verde to "Sincronizado ${situacaoSync.substringBefore(" · ")}"
    }
    Row(
        modifier.clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Conta e sincronização", onClick = abrir).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(brasao, null, Modifier.size(38.dp).clip(CircleShape))
        Column(Modifier.weight(1f)) {
            Text(if (conectado) SyncPc.conta ?: "Google Drive" else "Conectar o Drive", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(cor))
                Text(estado, style = MaterialTheme.typography.labelSmall, color = cor, maxLines = 1)
            }
            Text(CatalogoCurso.atual.curso, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
