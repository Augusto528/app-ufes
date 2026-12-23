package br.ufes.appufes.ui.telas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import java.math.BigDecimal

/** Fundo de tela com um brilho da cor no topo que some no preto. */
fun Modifier.fundoTela(cor: Color): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(cor.copy(alpha = 0.13f), Color.Transparent), startY = 0f, endY = 300.dp.toPx()))
}

/** Dentro de uma lista com margem lateral de [margem] dp: ocupa a tela de ponta a ponta. */
fun Modifier.larguraToda(margem: Int): Modifier = layout { m, limites ->
    val m2 = margem.dp.roundToPx() * 2
    val p = m.measure(limites.copy(minWidth = limites.maxWidth + m2, maxWidth = limites.maxWidth + m2))
    layout(limites.maxWidth, p.height) { p.place(-m2 / 2, 0) }
}

/** Título grande da tela, com subtítulo curto opcional. */
@Composable
fun TituloTela(titulo: String, subtitulo: String? = null) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(titulo, style = MaterialTheme.typography.headlineLarge)
        subtitulo?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Topo de uma aba: linha pequena em cima, título grande e, à direita, a ação principal. */
@Composable
fun CabecalhoTela(titulo: String, sobre: String, direita: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(sobre, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(titulo, style = MaterialTheme.typography.headlineLarge)
        }
        direita?.invoke()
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

/** Nome de um grupo de seções: pequeno, em maiúsculas. */
@Composable
fun TituloGrupo(titulo: String) = Text(
    titulo.uppercase(), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
    letterSpacing = 0.08.em, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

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
fun BarraProgresso(fracao: Float, cor: Color, modifier: Modifier = Modifier, altura: Int = 6) {
    Box(modifier.fillMaxWidth().height(altura.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (fracao > 0f) Box(Modifier.fillMaxWidth(fracao.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(cor))
    }
}

/** Ícone num quadradinho arredondado, com fundo translúcido da cor. */
@Composable
fun IconeRedondo(icone: ImageVector, cor: Color, tamanho: Int = 40) {
    Box(Modifier.size(tamanho.dp).clip(RoundedCornerShape((tamanho * 0.3f).dp)).background(cor.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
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

/** Card que abre e fecha ao tocar: começa fechado e mostra o título e, na segunda linha, um resumo curto. */
@Composable
fun Secao(titulo: String, resumo: String, icone: ImageVector? = null, cor: Color? = null, comecaAberta: Boolean = false, conteudo: @Composable () -> Unit) {
    var aberta by rememberSaveable(titulo) { mutableStateOf(comecaAberta) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable { aberta = !aberta }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icone?.let { IconeRedondo(it, cor ?: MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (resumo.isNotBlank()) Text(resumo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (aberta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberta) "Recolher" else "Abrir")
        }
        if (aberta) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
    }
}

/** Filtro ou escolha em pílula: cinza quando solto, na cor de destaque quando escolhido. */
@Composable
fun ChipApp(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, leadingIcon: (@Composable () -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    FilterChip(
        selected, onClick, label, modifier, leadingIcon = leadingIcon, shape = CircleShape, border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.surfaceContainerHigh, labelColor = c.onSurface,
            selectedContainerColor = c.primary, selectedLabelColor = c.onPrimary, selectedLeadingIconColor = c.onPrimary,
        ),
    )
}

/** Botão secundário: pílula cinza, sem contorno. */
@Composable
fun BotaoNeutro(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, conteudo: @Composable RowScope.() -> Unit) = Button(
    onClick, modifier, enabled, content = conteudo,
    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface),
)
