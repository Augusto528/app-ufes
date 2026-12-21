package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.TituloTela
import br.ufes.appufes.ui.telas.fundoTela
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.Matricula
import br.ufes.appufes.dominio.Planejador
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime

/** Matérias da matriz já feitas e em curso (mesma regra do celular: situacaoNaMatriz). */
data class Situacao(val concluidas: Set<String>, val cursando: Set<String>)

@Composable
fun situacaoAtual(banco: BancoPc): Situacao {
    val minhas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val marcadas by banco.historico().concluidas().collectAsState(initial = emptyList())
    fun naMatriz(d: Disciplina) = CatalogoCurso.buscar(d.codigo, d.nome)?.nome
    return Situacao(
        minhas.filter { it.situacao == SituacaoDisciplina.APROVADO || it.situacao == SituacaoDisciplina.DISPENSADO }.mapNotNull(::naMatriz).toSet() + marcadas,
        minhas.filter { it.situacao == SituacaoDisciplina.CURSANDO && !it.arquivada }.mapNotNull(::naMatriz).toSet(),
    )
}

private val CORES = listOf(Color(0xFF2FD46B), Color(0xFF4FC3F7), Color(0xFFFFB74D), Color(0xFFBA68C8), Color(0xFFFF8A80), Color(0xFF81C784), Color(0xFFFFD54F), Color(0xFF7986CB))
private val VERMELHO = Color(0xFFFF6B6B)
private val DIAS = mapOf(DayOfWeek.MONDAY to "Seg", DayOfWeek.TUESDAY to "Ter", DayOfWeek.WEDNESDAY to "Qua", DayOfWeek.THURSDAY to "Qui",
    DayOfWeek.FRIDAY to "Sex", DayOfWeek.SATURDAY to "Sáb", DayOfWeek.SUNDAY to "Dom")

private fun hora(t: LocalTime) = "%02d:%02d".format(t.hour, t.minute)
private fun textoBloco(b: Planejador.Bloco) = "${DIAS[b.dia]} ${hora(b.inicio)}–${hora(b.fim)}"

/** Montador de horário: oferta importada (PDF do colegiado ou backup do celular), turmas escolhidas e choques. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaMatricula(banco: BancoPc) {
    val escopo = rememberCoroutineScope()
    val salva by banco.ofertas().ultima().collectAsState(initial = null)
    val sit = situacaoAtual(banco)
    val s = salva
    val oferta = remember(s?.dados) { s?.oferta }
    val escolhas = s?.turmasEscolhidas.orEmpty()
    val itens = remember(oferta, sit) { oferta?.let { Matricula.avaliar(it.disciplinas, sit.concluidas, sit.cursando, emptySet(), false) }.orEmpty() }
    val escolhidas = itens.mapNotNull { i -> escolhas[i.disciplina.codigo]?.let { t -> i.disciplina.turmas.firstOrNull { it.turma == t }?.let { i to it } } }
    val conflitos = Planejador.conflitos(escolhidas.associate { (i, t) -> i.nome to t.blocos })
    val emChoque = conflitos.flatMap { listOf(it.first, it.second) }.toSet()
    val corDe = escolhidas.mapIndexed { n, (i, _) -> i.disciplina.codigo to CORES[n % CORES.size] }.toMap()
    var status by remember { mutableStateOf(Matricula.Status.LIBERADA) }
    fun escolher(codigo: String, turma: String?) {
        val atual = s ?: return
        val novo = escolhas.toMutableMap().apply { if (turma == null) remove(codigo) else put(codigo, turma) }
        escopo.launch { banco.ofertas().salvar(atual.comEscolhas(novo)) }
    }

    LazyColumn(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).wrapContentWidth().widthIn(max = 1100.dp).fillMaxWidth(), contentPadding = PaddingValues(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TituloTela("Matrícula", "Monte o horário do próximo semestre")
            if (oferta == null) {
                Text("Importe o PDF \"Oferta de Disciplinas por Curso\" do Portal do Aluno (Importar › Oferta) para montar o horário do próximo semestre.", modifier = Modifier.padding(top = 12.dp))
                return@item
            }
            Text("Oferta ${oferta.semestre ?: ""} · ${oferta.disciplinas.size} disciplinas · ${escolhidas.size} escolhidas, ${escolhidas.sumOf { it.first.creditos ?: 0 }} créditos",
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            conflitos.forEach { (a, b) -> Text("Choque de horário: $a × $b", color = VERMELHO) }
            if (escolhidas.isNotEmpty()) Box(Modifier.padding(vertical = 12.dp)) {
                Grade(escolhidas.flatMap { (i, t) -> t.blocos.map { Triple(i.nome, it, corDe.getValue(i.disciplina.codigo)) } }, emChoque)
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Matricula.Status.entries.forEach { st ->
                    val n = itens.count { it.status == st }
                    if (n > 0) FilterChip(status == st, { status = st }, { Text("${st.rotulo} ($n)") })
                }
            }
        }
        items(itens.filter { it.status == status }.sortedWith(compareBy({ it.disciplina.periodo ?: 99 }, { it.nome })), key = { it.disciplina.codigo }) { i ->
            CardApp {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(i.nome, style = MaterialTheme.typography.titleMedium)
                    Text(listOfNotNull(i.disciplina.periodo?.let { "${it}º período" }, i.disciplina.codigo, i.creditos?.let { "$it créditos" }, "${i.disciplina.cargaHoraria} h").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                    if (i.faltam.isNotEmpty()) Text("Falta: " + i.faltam.joinToString(", "), color = VERMELHO, style = MaterialTheme.typography.bodySmall)
                    if (i.dependeDe.isNotEmpty()) Text("Depende de passar em: " + i.dependeDe.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    if (i.coPendentes.isNotEmpty()) Text("Cursar junto: " + i.coPendentes.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        i.disciplina.turmas.forEach { t ->
                            val sel = escolhas[i.disciplina.codigo] == t.turma
                            FilterChip(sel, { escolher(i.disciplina.codigo, if (sel) null else t.turma) }, {
                                Text("Turma ${t.turma}: ${t.blocos.joinToString(", ", transform = ::textoBloco)} · ${t.disponiveis} vagas" +
                                    t.docente.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())
                            })
                        }
                    }
                }
            }
        }
    }
}

/** Grade da semana proporcional ao horário, com a cor de cada matéria; borda vermelha nas que chocam. */
@Composable
private fun Grade(aulas: List<Triple<String, Planejador.Bloco, Color>>, emChoque: Set<String>) {
    val dias = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY) +
        aulas.map { it.second.dia }.filter { it >= DayOfWeek.SATURDAY }.distinct().sorted()
    if (aulas.isEmpty()) return
    val inicio = aulas.minOf { it.second.inicio.hour }
    val fim = aulas.maxOf { it.second.fim.let { f -> if (f.minute > 0) f.hour + 1 else f.hour } }
    val porHora = 40.dp
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(36.dp))
            dias.forEach { Text(DIAS.getValue(it), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.width(36.dp).height(porHora * (fim - inicio))) {
                (inicio until fim).forEach { h -> Text("%02d".format(h), Modifier.offset(y = porHora * (h - inicio)), style = MaterialTheme.typography.labelSmall) }
            }
            dias.forEach { dia ->
                Box(Modifier.weight(1f).height(porHora * (fim - inicio)).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                    aulas.filter { it.second.dia == dia }.forEach { (nome, b, cor) ->
                        val topo = (b.inicio.hour - inicio) + b.inicio.minute / 60f
                        val altura = (b.fim.toSecondOfDay() - b.inicio.toSecondOfDay()) / 3600f
                        Box(
                            Modifier.offset(y = porHora * topo).fillMaxWidth().height(porHora * altura).padding(1.dp).clip(MaterialTheme.shapes.small)
                                .background(cor.copy(alpha = 0.25f))
                                .let { if (nome in emChoque) it.border(2.dp, VERMELHO, MaterialTheme.shapes.small) else it }.padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(nome, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 3)
                        }
                    }
                }
            }
        }
    }
}
