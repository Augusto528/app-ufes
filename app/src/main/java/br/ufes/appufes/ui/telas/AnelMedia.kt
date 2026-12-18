package br.ufes.appufes.ui.telas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

/** Anel com a média parcial (0 a 10); cor de alerta abaixo da média de aprovação. */
@Composable
fun AnelMedia(media: BigDecimal?, mediaAprovacao: BigDecimal, tamanho: Int = 64) {
    val trilho = MaterialTheme.colorScheme.surfaceVariant
    val cor = when {
        media == null -> trilho
        media >= mediaAprovacao -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    val texto = media?.let(::formatarNota) ?: "—"
    Box(
        Modifier.size(tamanho.dp).semantics { contentDescription = "Média parcial $texto" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(tamanho.dp)) {
            val traco = Stroke(width = size.minDimension * 0.1f)
            drawArc(trilho, 0f, 360f, false, style = traco)
            if (media != null) drawArc(cor, -90f, 360f * (media.toFloat() / 10f).coerceIn(0f, 1f), false, style = traco)
        }
        Text(texto, style = if (tamanho >= 80) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
