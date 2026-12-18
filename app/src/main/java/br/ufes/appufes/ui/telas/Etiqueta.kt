package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.theme.Etiquetas

/** Etiqueta colorida pequena (texto na cor, fundo translúcido da mesma cor). */
@Composable
fun Etiqueta(texto: String, cor: Color) {
    Text(
        texto,
        color = cor,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(cor.copy(alpha = 0.16f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

fun corDaLinha(sigla: String): Color = when (sigla) {
    "C" -> Etiquetas.azul
    "CA" -> Etiquetas.amarelo
    "E" -> Etiquetas.laranja
    "SE" -> Etiquetas.verde
    "T" -> Etiquetas.roxo
    else -> Etiquetas.rosa
}
