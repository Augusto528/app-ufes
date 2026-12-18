package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Semestre
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.ui.theme.Etiquetas
import java.math.BigDecimal

/**
 * Resumo do semestre: médias (nota final real ou parcial marcada), faltas, CR do semestre e a evolução do CR.
 * Matéria sem nota fica fora das médias (não vira zero).
 */
@Composable
fun ResumoSemestre(
    semestre: Semestre, semestres: List<Semestre>, disciplinas: List<Disciplina>, todas: List<Disciplina>,
    resultados: Map<Long, ResultadoNotas>, frequencias: Map<Long, ResultadoFrequencia?>, fechar: () -> Unit,
) {
    val ativas = disciplinas.filter { !it.arquivada }
    fun nota(d: Disciplina): Pair<BigDecimal, Boolean>? =
        d.notaFinal?.let { it to true } ?: resultados[d.id]?.let { r -> r.notaFinal?.let { it to true } ?: r.mediaParcial?.let { it to false } }
    val comNota = ativas.mapNotNull { d -> nota(d)?.let { d to it } }
    val parcial = comNota.any { !it.second.second }
    val crSemestre = MotorCR.calcular(comNota.filter { it.first.creditos > 0 }.map { MotorCR.Tentativa(it.second.first, it.first.creditos) })
    val faltas = ativas.sumOf { frequencias[it.id]?.faltasRegistradas ?: 0 }
    val ordem = semestres.sortedBy { it.nome }
    // CR acumulado até cada semestre, só com notas finais (o atual entra com as parciais, marcado como projeção).
    val evolucao = ordem.takeWhile { it.nome <= semestre.nome }.runningFold(emptyList<MotorCR.Tentativa>() to "") { (acc, _), s ->
        val t = if (s.id == semestre.id) comNota.filter { it.first.creditos > 0 }.map { MotorCR.Tentativa(it.second.first, it.first.creditos) }
        else todas.filter { it.semestreId == s.id }.mapNotNull(::tentativaCr)
        (acc + t) to s.nome
    }.drop(1).mapNotNull { (acc, nome) -> MotorCR.calcular(acc)?.let { nome to it } }
    val melhor = comNota.maxByOrNull { it.second.first }
    val pior = comNota.minByOrNull { it.second.first }

    Dialog(onDismissRequest = fechar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).fundoTela(MaterialTheme.colorScheme.primary).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = fechar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Fechar") }
                        TituloTela("Resumo de ${semestre.nome}", if (parcial) "Com notas parciais: é projeção até sair a nota final" else "Notas finais")
                    }
                }
                item {
                    CardApp {
                        Row {
                            NumeroGrande(crTexto(crSemestre), "CR do semestre" + if (parcial) " (proj.)" else "", corFaixa(crSemestre), Modifier.weight(1f))
                            NumeroGrande("${comNota.count { it.second.first >= it.first.mediaAprovacao }}/${ativas.size}", "acima da média", modifier = Modifier.weight(1f))
                            NumeroGrande("$faltas h", "de falta", modifier = Modifier.weight(1f))
                        }
                        melhor?.let { Text("Melhor: ${it.first.nome} (${formatarNota(it.second.first)})", style = MaterialTheme.typography.bodySmall, color = Etiquetas.verde) }
                        if (pior != null && pior != melhor) Text("Pede atenção: ${pior.first.nome} (${formatarNota(pior.second.first)})", style = MaterialTheme.typography.bodySmall, color = corFaixa(pior.second.first))
                    }
                }
                if (evolucao.size > 1) item {
                    CardApp {
                        Text("Evolução do CR acumulado", style = MaterialTheme.typography.titleMedium)
                        val min = evolucao.minOf { it.second }.min(BigDecimal(5))
                        evolucao.forEach { (nome, v) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(nome, Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                // Escala a partir de um piso para as diferenças aparecerem; o número ao lado é o valor real.
                                Box(Modifier.weight(1f)) { BarraProgresso(((v - min).toFloat() / (BigDecimal.TEN - min).toFloat()), corFaixa(v)) }
                                Text(crTexto(v), Modifier.width(44.dp), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                item { TituloSecao("Por matéria") }
                items(ativas, key = { it.id }) { d ->
                    val n = nota(d)
                    val f = frequencias[d.id]
                    CardApp {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.nome, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(
                                    listOfNotNull(d.situacao.rotulo, f?.let { "${it.faltasRegistradas}/${it.limite} h de falta" }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(n?.first?.let(::formatarNota) ?: "—", style = MaterialTheme.typography.headlineSmall, color = corFaixa(n?.first))
                                Text(when { n == null -> "sem nota"; n.second -> "final"; else -> "parcial" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item { Folga() }
            }
        }
    }
}

/** Fim do período: a partir de 14 dias antes do último dia do semestre (data cadastrada ou calendário oficial). */
fun semestreTerminando(s: Semestre, hoje: java.time.LocalDate = java.time.LocalDate.now()): Boolean {
    val fim = s.fim ?: br.ufes.appufes.dominio.CalendarioUfes.periodo(s.nome)?.second ?: return false
    return !hoje.isBefore(fim.minusDays(14))
}

