package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.data.AtividadeComplementar
import br.ufes.appufes.data.ExtrasDao
import br.ufes.appufes.dominio.AtividadesComplementares
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.ui.theme.Etiquetas

/**
 * Aba Atividades, igual no celular e no PC: quanto conta para o mínimo do PPC, o limite por eixo e a lista.
 * [abrir] mostra a janela de registrar ou editar, que é de cada aparelho; sem argumento é uma atividade nova.
 */
@Composable
fun TelaAtividades(extras: ExtrasDao, abrir: (AtividadeComplementar?) -> Unit) {
    val atividades by remember(extras) { extras.atividades() }.collectAsState(initial = emptyList())
    val r = AtividadesComplementares.resumo(atividades.map { it.categoria to it.horas })
    val minimo = AtividadesComplementares.MINIMO
    val limite = AtividadesComplementares.MAXIMO_EIXO
    val sem = atividades.count { it.arquivo.isBlank() }
    PaginaCurso {
        item { CabecalhoTela("Atividades", "Certificados e horas") { Button({ abrir(null) }) { Text("Registrar", fontWeight = FontWeight.Bold) } } }
        item {
            LadoALado(minimo = 190.dp, espaco = 12.dp, itens = listOf(
                { m ->
                    CartaoNumero("Atividades complementares", "${r.contam} h", "de $minimo h · " + if (r.faltam > 0) "faltam ${r.faltam} h" else "mínimo cumprido", Etiquetas.azul, m) {
                        BarraDupla(if (minimo == 0) 1f else r.contam / minimo.toFloat(), 0f, altura = 8)
                    }
                },
                { m -> CartaoNumero("Sem certificado anexado", "$sem", "de " + plural(atividades.size, "atividade"), Etiquetas.laranja, m) },
            ))
        }
        item {
            val c = MaterialTheme.colorScheme
            CardApp {
                Text("Limite por eixo", style = MaterialTheme.typography.titleMedium)
                Text("Cada eixo conta no máximo $limite h para as $minimo h. Regras do PPC ${CatalogoCurso.atual.ppc}.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                LadoALado(minimo = 220.dp, espaco = 14.dp, itens = r.eixos.map { e ->
                    { m ->
                        val passou = e.registradas > e.contam
                        Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text(e.eixo.rotulo, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("${e.registradas} h de $limite h" + if (passou) " · contam ${e.contam} h" else "", style = MaterialTheme.typography.labelMedium, color = if (passou) Etiquetas.amarelo else c.onSurfaceVariant)
                            }
                            BarraDupla(e.registradas / limite.coerceAtLeast(1).toFloat(), 0f, corEixo(e.eixo), 6)
                        }
                    }
                })
                if (r.semTipo > 0) Text("${r.semTipo} h sem tipo do PPC ficam fora da conta. Toque na atividade e escolha o tipo.", style = MaterialTheme.typography.bodySmall, color = Etiquetas.amarelo)
            }
        }
        item {
            Secao("Suas atividades", if (atividades.isEmpty()) "nenhuma registrada" else "${atividades.size} ${if (atividades.size == 1) "registrada" else "registradas"} · $sem sem certificado", comecaAberta = true) {
                atividades.forEach { a -> LinhaAtividade(a) { abrir(a) } }
                if (atividades.isEmpty()) EstadoVazio(Icons.Outlined.WorkspacePremium, "Registre palestras, monitoria, IC, extensão e outras atividades.") {
                    Button({ abrir(null) }) { Text("Registrar atividade") }
                }
            }
        }
        item {
            CardApp {
                Text("Pedir o registro à coordenação", style = MaterialTheme.typography.titleMedium)
                Text("O registro oficial é pelo e-mail da coordenação.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Folga() }
    }
}

/** Divide a largura em colunas iguais de pelo menos [minimo]; o que não couber desce para a linha de baixo. */
@Composable
private fun LadoALado(minimo: Dp, espaco: Dp, itens: List<@Composable (Modifier) -> Unit>) = BoxWithConstraints {
    val colunas = ((maxWidth + espaco) / (minimo + espaco)).toInt().coerceIn(1, itens.size.coerceAtLeast(1))
    Column(verticalArrangement = Arrangement.spacedBy(espaco)) {
        itens.chunked(colunas).forEach { linha ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(espaco)) {
                linha.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LinhaAtividade(a: AtividadeComplementar, abrir: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val tipo = AtividadesComplementares.tipo(a.categoria)
    val temArquivo = a.arquivo.isNotBlank()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceContainerHigh).clickable(onClick = abrir).padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val tracejado = c.onSurfaceVariant.copy(alpha = 0.6f)
        Box(
            Modifier.size(44.dp, 52.dp).clip(MaterialTheme.shapes.small).background(if (temArquivo) Etiquetas.vermelho.copy(alpha = 0.2f) else c.surfaceContainerHighest)
                .drawBehind { if (!temArquivo) drawRoundRect(tracejado, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))) },
            contentAlignment = Alignment.Center,
        ) {
            if (temArquivo) Text(a.arquivo.substringAfterLast('.', "PDF").uppercase().take(4), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Etiquetas.vermelho)
            else Text("+", fontSize = 20.sp, color = c.onSurfaceVariant)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(a.descricao, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta(tipo?.eixo?.rotulo ?: "Sem tipo", corEixo(tipo?.eixo))
                a.data?.let { Text(it.format(DATA_LONGA), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            val linha = listOfNotNull(tipo?.nome ?: a.categoria.ifBlank { null }, if (temArquivo) null else "sem certificado").joinToString(" · ")
            if (linha.isNotEmpty()) Text(linha, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        Text("${a.horas} h", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    }
}
