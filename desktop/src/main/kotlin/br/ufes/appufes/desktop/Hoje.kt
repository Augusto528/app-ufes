package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.dominio.AgendaEstudo
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Topo do painel, focado no hoje: próxima aula, próxima avaliação, estudo do dia e notas para lançar.
 * Cada linha abre a tela certa. Some quando não há nada.
 */
@Composable
fun CardHoje(
    banco: BancoPc, disciplinas: List<Disciplina>, aulas: List<Aula>, avaliacoes: List<Avaliacao>,
    abrirDisciplina: (Long) -> Unit, abrir: (String) -> Unit,
) {
        val agora = LocalDateTime.now()
    val hoje = agora.toLocalDate()
    val nomes = disciplinas.filter { !it.arquivada }.associate { it.id to it.nome }
    val proximaAula = aulas.filter { it.estado == EstadoAula.PREVISTA && it.disciplinaId in nomes && LocalDateTime.of(it.data, it.fim) > agora }
        .minWithOrNull(compareBy({ it.data }, { it.inicio }))
    val pendentes = avaliacoes.filter { it.nota == null && it.disciplinaId in nomes }
    val proximaProva = pendentes.filter { it.data != null && !it.data.isBefore(hoje) }.minByOrNull { it.data!! }
    val semNota = pendentes.count { it.data != null && it.data.isBefore(hoje) }
    var estudo by remember { mutableStateOf<List<AgendaEstudo.Bloco>>(emptyList()) }
    LaunchedEffect(avaliacoes) { estudo = runCatching { EstudoPc.plano(banco, hoje).blocos.filter { it.dia == hoje } }.getOrDefault(emptyList()) }

    if (proximaAula == null && proximaProva == null && semNota == 0 && estudo.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(Etiquetas.azul.copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainer)))
            .padding(vertical = 8.dp),
    ) {
        Text("Hoje, " + hoje.format(DATA_CURTA), Modifier.padding(horizontal = 18.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        proximaAula?.let { a ->
            val quando = when (a.data) {
                hoje -> if (LocalDateTime.of(a.data, a.inicio) <= agora) "agora, até ${hora(a.fim)}" else "hoje às ${hora(a.inicio)}"
                hoje.plusDays(1) -> "amanhã às ${hora(a.inicio)}"
                else -> "${a.data.format(DATA_CURTA)} às ${hora(a.inicio)}"
            }
            LinhaHoje(Icons.Outlined.Schedule, Etiquetas.verde, "Próxima aula", "${nomes[a.disciplinaId]} · $quando") { abrirDisciplina(a.disciplinaId) }
        }
        proximaProva?.let { p ->
            val dias = ChronoUnit.DAYS.between(hoje, p.data!!)
            val quando = when (dias) { 0L -> "hoje"; 1L -> "amanhã"; else -> "em $dias dias (${p.data!!.format(DATA_CURTA)})" }
            LinhaHoje(Icons.Outlined.Event, if (dias <= 2) Etiquetas.vermelho else Etiquetas.amarelo, "Próxima avaliação", "${p.nome} de ${nomes[p.disciplinaId]} · $quando") {
                abrirDisciplina(p.disciplinaId)
            }
        }
        if (estudo.isNotEmpty()) LinhaHoje(
            Icons.Outlined.School, Etiquetas.roxo, "Estudo de hoje · ${estudo.sumOf { it.horas }} h",
            estudo.joinToString(" · ") { "${it.horas} h ${abreviarNome(it.materia)}" },
        ) { abrir("estudo") }
        if (semNota > 0) LinhaHoje(Icons.Outlined.EditNote, Etiquetas.laranja, "Pendências", if (semNota == 1) "1 avaliação já passou e está sem nota" else "$semNota avaliações já passaram e estão sem nota") {
            abrir("lancar")
        }
    }
}

@Composable
private fun LinhaHoje(icone: ImageVector, cor: Color, titulo: String, texto: String, abrir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = abrir).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconeRedondo(icone, cor, 36)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(texto, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
/** Nome curto: "Circuitos Elétricos II" vira "Circ. Elét. II" (igual ao do celular). */
fun abreviarNome(nome: String) = nome.split(' ').filter { it.length > 2 || it.uppercase() == it }
    .joinToString(" ") { if (it.length > 6 && it.uppercase() != it) it.take(4) + "." else it }
