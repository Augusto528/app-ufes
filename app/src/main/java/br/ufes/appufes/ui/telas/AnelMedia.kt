package br.ufes.appufes.ui.telas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

/** Anel com a média parcial (0 a 10) e um brilho leve da mesma cor em volta; cor de alerta abaixo da média de aprovação. */
@Composable
fun AnelMedia(media: BigDecimal?, mediaAprovacao: BigDecimal, tamanho: Int = 72) {
    val trilho = MaterialTheme.colorScheme.surfaceVariant
    val fundo = MaterialTheme.colorScheme.surfaceContainer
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
            if (media != null) {
                val raio = size.minDimension * 0.78f
                drawCircle(Brush.radialGradient(0.55f to cor.copy(alpha = 0.32f), 1f to Color.Transparent, center = center, radius = raio), raio)
                drawCircle(fundo, size.minDimension / 2) // o brilho fica só do lado de fora
            }
            val traco = Stroke(width = size.minDimension * 0.1f)
            val folga = Offset(traco.width / 2, traco.width / 2)
            val area = Size(size.width - traco.width, size.height - traco.width)
            drawArc(trilho, 0f, 360f, false, folga, area, style = traco)
            if (media != null) drawArc(cor, -90f, 360f * (media.toFloat() / 10f).coerceIn(0f, 1f), false, folga, area, style = traco)
        }
        Text(texto, style = if (tamanho >= 80) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
}
