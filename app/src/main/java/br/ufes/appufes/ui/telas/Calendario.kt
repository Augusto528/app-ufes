package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.LocalDate

/** Próximas datas do calendário acadêmico (o PC usa a mesma). */
@Composable
fun DatasUfes(tudo: Boolean) {
    val hoje = LocalDate.now()
    CardApp {
        CalendarioUfes.proximos(hoje, if (tudo) 40 else 5).forEachIndexed { i, ev -> LinhaCalendario(ev, hoje, destaque = i == 0) }
        Text(
            "Fonte: Res. CEPE 139/2025 com alterações e Res. CEPE 173/2026",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Linha do calendário: chip com dia grande e mês, ícone por tipo e o nome. */
@Composable
fun LinhaCalendario(ev: CalendarioUfes.Evento, hoje: LocalDate, destaque: Boolean) {
    val (icone, cor) = when (ev.tipo) {
        CalendarioUfes.Tipo.PROVAS -> Icons.Outlined.Quiz to Etiquetas.vermelho
        CalendarioUfes.Tipo.FERIADO -> Icons.Outlined.Celebration to Etiquetas.amarelo
        CalendarioUfes.Tipo.RECESSO -> Icons.Outlined.BeachAccess to Etiquetas.laranja
        CalendarioUfes.Tipo.PRAZO -> Icons.Outlined.Schedule to Etiquetas.azul
        CalendarioUfes.Tipo.SEMESTRE -> Icons.Outlined.School to Etiquetas.verde
    }
    val agora = !ev.inicio.isAfter(hoje) && !ev.fim.isBefore(hoje)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.width(52.dp).clip(MaterialTheme.shapes.medium).background(if (destaque || agora) cor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${ev.inicio.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = if (destaque || agora) cor else MaterialTheme.colorScheme.onSurface)
            Text(ev.inicio.month.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR).trimEnd('.').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(ev.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = if (destaque) FontWeight.Bold else FontWeight.Normal)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icone, null, tint = cor, modifier = Modifier.size(14.dp))
                Text(
                    when {
                        agora -> "agora" + if (ev.fim != ev.inicio) " · até ${ev.fim.format(DATA_CURTA)}" else ""
                        ev.fim != ev.inicio -> "até ${ev.fim.format(DATA_CURTA)}"
                        else -> "em ${plural(java.time.temporal.ChronoUnit.DAYS.between(hoje, ev.inicio).toInt(), "dia")}"
                    },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
