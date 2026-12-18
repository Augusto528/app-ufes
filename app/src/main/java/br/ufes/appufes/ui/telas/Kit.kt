package br.ufes.appufes.ui.telas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.math.BigDecimal

/** Fundo de tela com um brilho da cor no topo que some no preto. */
fun Modifier.fundoTela(cor: Color): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(cor.copy(alpha = 0.32f), Color.Transparent), startY = 0f, endY = 900f))
}

/** Título grande da tela, com subtítulo curto opcional. */
@Composable
fun TituloTela(titulo: String, subtitulo: String? = null) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(titulo, style = MaterialTheme.typography.headlineLarge)
        subtitulo?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Título de seção, com ação opcional à direita. */
@Composable
fun TituloSecao(titulo: String, direita: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        direita?.invoke()
    }
}

/** Número grande com rótulo pequeno embaixo. */
@Composable
fun NumeroGrande(valor: String, rotulo: String, cor: Color = MaterialTheme.colorScheme.onSurface, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(valor, style = MaterialTheme.typography.headlineMedium, color = cor, maxLines = 1)
        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Barra arredondada de 0 a 1. */
@Composable
fun BarraProgresso(fracao: Float, cor: Color, modifier: Modifier = Modifier, altura: Int = 8) {
    Box(modifier.fillMaxWidth().height(altura.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (fracao > 0f) Box(Modifier.fillMaxWidth(fracao.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(cor))
    }
}

/** Ícone redondo com fundo translúcido da cor. */
@Composable
fun IconeRedondo(icone: ImageVector, cor: Color, tamanho: Int = 40) {
    Box(Modifier.size(tamanho.dp).clip(CircleShape).background(cor.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(icone, null, tint = cor, modifier = Modifier.size((tamanho * 0.55f).dp))
    }
}

/** Estado vazio: ícone, frase e uma ação. */
@Composable
fun EstadoVazio(icone: ImageVector, texto: String, acao: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconeRedondo(icone, MaterialTheme.colorScheme.primary, 52)
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        acao?.invoke()
    }
}

/** Cor por faixa de nota (0 a 10): abaixo de 5, de 5 a 7, 7 ou mais. */
fun corFaixa(v: BigDecimal?): Color = when {
    v == null -> Color(0xFF8A8A94)
    v < BigDecimal(5) -> br.ufes.appufes.ui.theme.Etiquetas.vermelho
    v < BigDecimal(7) -> br.ufes.appufes.ui.theme.Etiquetas.amarelo
    else -> br.ufes.appufes.ui.theme.Etiquetas.verde
}

/** Plural simples: "1 aula", "3 aulas". */
fun plural(n: Int, um: String, varios: String = um + "s") = "$n ${if (n == 1) um else varios}"

/** Espaço no fim das listas, acima da barra de navegação. */
@Composable
fun Folga() = Spacer(Modifier.height(24.dp))

/** Card padrão do app: cantos grandes, superfície única, anima mudanças de tamanho. */
@Composable
fun CardApp(modifier: Modifier = Modifier, conteudo: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).animateContentSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { conteudo() }
}
