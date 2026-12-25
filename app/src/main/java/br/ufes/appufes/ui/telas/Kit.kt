package br.ufes.appufes.ui.telas

import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import br.ufes.appufes.dominio.ProcuraVersao
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.launch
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
fun Secao(titulo: String, resumo: String, icone: ImageVector? = null, cor: Color? = null, comecaAberta: Boolean = false, dentro: Boolean = false, conteudo: @Composable () -> Unit) {
    var aberta by rememberSaveable(titulo) { mutableStateOf(comecaAberta) }
    Secao(titulo, resumo, aberta, { aberta = !aberta }, icone, cor, dentro, conteudo = conteudo)
}

/** O mesmo card, com quem chama decidindo se está aberto. [dentro]: seção dentro de outra, um tom acima. [direita]: algo curto antes da seta, como uma nota. */
@Composable
fun Secao(
    titulo: String, resumo: String, aberta: Boolean, alternar: () -> Unit, icone: ImageVector? = null, cor: Color? = null, dentro: Boolean = false,
    direita: (@Composable () -> Unit)? = null, conteudo: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(if (dentro) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer).animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = alternar).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icone?.let { IconeRedondo(it, cor ?: MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                if (resumo.isNotBlank()) Text(resumo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            direita?.invoke()
            Icon(if (aberta) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberta) "Recolher" else "Abrir")
        }
        if (aberta) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { conteudo() }
    }
}

/** Escolha entre poucas opções numa pílula só. */
@Composable
fun Segmentos(opcoes: List<String>, escolhida: Int, modifier: Modifier = Modifier, fundo: Color = MaterialTheme.colorScheme.surfaceContainer, escolher: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.clip(CircleShape).background(fundo).padding(4.dp)) {
        opcoes.forEachIndexed { i, t ->
            // Nome maior ganha mais espaço, para nenhum ser cortado em tela estreita.
            Box(
                Modifier.weight(t.length + 3f).clip(CircleShape).background(if (i == escolhida) c.surfaceContainerHighest else Color.Transparent)
                    .selectable(i == escolhida, role = Role.Tab) { escolher(i) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (i == escolhida) c.onSurface else c.onSurfaceVariant, maxLines = 1, softWrap = false) }
        }
    }
}

/** Card de destaque: brilho da cor do app no canto. */
@Composable
fun CardBrilho(conteudo: @Composable () -> Unit) {
    val cor = MaterialTheme.colorScheme.primary
    CardApp(Modifier.clip(MaterialTheme.shapes.large).drawWithContent {
        drawContent()
        val centro = Offset(size.width - 30.dp.toPx(), 10.dp.toPx())
        val raio = 170.dp.toPx()
        drawCircle(Brush.radialGradient(0f to cor.copy(alpha = 0.18f), 0.5f to cor.copy(alpha = 0.13f), 1f to Color.Transparent, center = centro, radius = raio), raio, centro)
    }, conteudo)
}

/** Número grande com a barra do que já foi e, mais clara, do que está em andamento. */
@Composable
fun Andamento(rotulo: String, valor: String, detalhe: String, feito: Float, cursando: Float, legendaFeito: String) {
    val c = MaterialTheme.colorScheme
    CardBrilho {
        Text(rotulo, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.headlineLarge, fontSize = 44.sp, lineHeight = 48.sp, color = c.primary)
        Text(detalhe, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        BarraDupla(feito, cursando)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(legendaFeito to c.primary, "Cursando" to c.primary.copy(alpha = 0.4f), "Faltam" to c.surfaceContainerHighest).forEach { (t, cor) -> ItemLegenda(t, cor) }
        }
    }
}

/** Quadradinho da cor e o que ela quer dizer. */
@Composable
fun ItemLegenda(texto: String, cor: Color) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(Modifier.size(10.dp).background(cor, RoundedCornerShape(3.dp)))
    Text(texto, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Barra com duas partes seguidas: feito e em andamento. */
@Composable
fun BarraDupla(feito: Float, andamento: Float, cor: Color = MaterialTheme.colorScheme.primary, altura: Int = 9) {
    val a = feito.coerceIn(0f, 1f)
    val b = andamento.coerceIn(0f, 1f - a)
    Row(Modifier.fillMaxWidth().height(altura.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        if (a > 0f) Box(Modifier.weight(a).fillMaxHeight().background(cor))
        if (b > 0f) Box(Modifier.weight(b).fillMaxHeight().background(cor.copy(alpha = 0.4f)))
        if (a + b < 1f) Spacer(Modifier.weight(1f - a - b))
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

/** "Procurar atualizações" dos Ajustes: procura ao tocar e mostra o resultado na própria linha. */
@Composable
fun LinhaAtualizacoes(procurar: suspend () -> ProcuraVersao) {
    val escopo = rememberCoroutineScope()
    var estado by remember { mutableStateOf(ProcuraVersao.PARADA) }
    val procurando = estado == ProcuraVersao.PROCURANDO
    CardApp(Modifier.clip(MaterialTheme.shapes.large).clickable(enabled = !procurando, role = Role.Button) {
        estado = ProcuraVersao.PROCURANDO
        escopo.launch { estado = procurar() }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconeRedondo(Icons.Outlined.SystemUpdateAlt, Etiquetas.azul)
            Column(Modifier.weight(1f)) {
                Text("Procurar atualizações", style = MaterialTheme.typography.titleMedium)
                Text(estado.texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (procurando) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Icon(Icons.Outlined.Refresh, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
