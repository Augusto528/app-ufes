package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.ui.telas.corFaixa
import br.ufes.appufes.ui.telas.crTexto
import br.ufes.appufes.ui.telas.formatarNota
import br.ufes.appufes.ui.telas.lerNota
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/** "E se": nota final esperada em cada matéria em curso e o CR que daria. É PROJEÇÃO, não altera nada. */
@Composable
fun SimuladorCr(
    cursando: List<Disciplina>, sugestao: (Disciplina) -> BigDecimal?, historico: List<MotorCR.Tentativa>, crAtual: BigDecimal?, fechar: () -> Unit,
) {
    // Começa igual à projeção do painel: nota exata de cada matéria; sem nota = fora da conta (não vira 7 nem 0).
    val inicial = remember(cursando) { cursando.associate { it.id to sugestao(it) } }
    val notas = remember { mutableStateMapOf<Long, BigDecimal?>().apply { putAll(inicial) } }
    val projetado = MotorCR.calcular(historico + cursando.mapNotNull { d -> notas[d.id]?.let { MotorCR.Tentativa(it, d.creditos) } })
    val dif = if (projetado != null && crAtual != null) projetado.setScale(2, RoundingMode.DOWN) - crAtual.setScale(2, RoundingMode.DOWN) else null
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("E se…") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(corFaixa(projetado).copy(alpha = 0.14f)).padding(14.dp)) {
                    Text("CR projetado", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(crTexto(projetado), style = MaterialTheme.typography.displaySmall, color = corFaixa(projetado))
                        dif?.let { d ->
                            Text((if (d.signum() >= 0) "+" else "") + d.toPlainString().replace('.', ','), style = MaterialTheme.typography.titleMedium,
                                color = if (d.signum() < 0) Etiquetas.vermelho else Etiquetas.verde, modifier = Modifier.padding(bottom = 6.dp))
                        }
                    }
                    Text("atual ${crTexto(crAtual)} · projeção, não é nota real", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (cursando.isEmpty()) Text("Nenhuma matéria em curso com créditos.")
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    cursando.forEach { d ->
                        val v = notas[d.id]
                        var texto by remember(d.id, v) { mutableStateOf(v?.let(::formatarNota) ?: "") }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(d.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(if (v == null) "sem nota · fora da conta" else "${d.creditos} cr" + (inicial[d.id]?.let { " · parcial ${formatarNota(it)}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedTextField(texto, { t -> texto = t; lerNota(t).getOrNull()?.let { notas[d.id] = it } }, Modifier.width(76.dp), singleLine = true,
                                isError = texto.isNotBlank() && lerNota(texto).getOrNull() == null, textStyle = MaterialTheme.typography.bodyMedium,
                                placeholder = { Text("—") })
                        }
                        if (v != null) Slider(
                            value = v.toFloat().coerceIn(0f, 10f),
                            onValueChange = { notas[d.id] = BigDecimal((it * 10).roundToInt()).divide(BigDecimal.TEN) },
                            valueRange = 0f..10f, steps = 99, colors = SliderDefaults.colors(thumbColor = corFaixa(v), activeTrackColor = corFaixa(v)),
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { notas.clear(); notas.putAll(inicial) }) { Text("Voltar ao início") } },
        confirmButton = { TextButton(onClick = fechar) { Text("Fechar") } },
    )
}

/** "7,5" ou "7.5" → 7.5; vazio → null. */
private fun lerNota(t: String): BigDecimal? = t.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toBigDecimalOrNull()
