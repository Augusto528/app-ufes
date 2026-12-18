package br.ufes.appufes.ui.telas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Horario
import br.ufes.appufes.data.TipoAula
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.SituacaoFrequencia
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
val DATA_CURTA: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd/MM", PT_BR)
val DATA_LONGA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun nomeDia(d: DayOfWeek) = d.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercase() }
fun hora(t: LocalTime): String = t.format(HORA)
fun lerHora(t: String): LocalTime? = runCatching { LocalTime.parse(t.trim().padStart(5, '0'), HORA) }.getOrNull()
fun lerData(t: String): LocalDate? = br.ufes.appufes.dominio.Datas.ler(t)

/** Barra de faltas usadas e o que ainda pode faltar, como no card de cada matéria. */
/** Frequência em uma linha: horas de falta e de presença. */
@Composable
fun LinhaFrequencia(r: ResultadoFrequencia) {
    val cor = when (r.situacao) {
        SituacaoFrequencia.OK -> MaterialTheme.colorScheme.onSurfaceVariant
        SituacaoFrequencia.ATENCAO -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    Text("Faltas ${r.faltasRegistradas} h · Presenças ${r.horasPresente} h", color = cor, style = MaterialTheme.typography.bodyMedium)
}

/** Faltas restantes, com o mesmo critério de cor. */
@Composable
fun TextoFaltasRestantes(r: ResultadoFrequencia) {
    val cor = if (r.situacao == SituacaoFrequencia.OK) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
    Text(
        if (r.situacao == SituacaoFrequencia.REPROVADO) "Limite de faltas excedido (${r.faltasRegistradas} de ${r.limite} h)"
        else "Pode faltar mais ${r.faltasRestantes} h (${r.podeFaltarEncontros} aula(s)) · limite ${r.limite} h",
        color = cor, fontWeight = FontWeight.SemiBold,
    )
}

fun marcarFalta(a: Aula, faltei: Boolean): Aula =
    if (faltei) a.copy(estado = EstadoAula.REALIZADA, participei = false, chamada = null, faltaManual = true)
    else a.copy(estado = EstadoAula.PREVISTA, participei = null, chamada = null, faltaManual = null)

/** Uma aula com a chave "Faltei". Sem marcar nada, aula passada conta como presença. */
@Composable
fun LinhaPresenca(aula: Aula, titulo: String?, salvar: (Aula) -> Unit, abrir: (() -> Unit)? = null) {
    val faltei = MotorFrequencia.faltaRegistrada(aula.info())
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).let { m -> if (abrir != null) m.clickable(onClick = abrir) else m }) {
            titulo?.let { Text(it, fontWeight = FontWeight.SemiBold) }
            Text(
                "${aula.data.format(DATA_CURTA)} · ${hora(aula.inicio)}–${hora(aula.fim)} · ${aula.unidades} h" +
                    if (aula.estado == EstadoAula.NAO_ACONTECEU || aula.estado == EstadoAula.CANCELADA) " · não houve aula" else "",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        FilterChip(selected = faltei, onClick = { salvar(marcarFalta(aula, !faltei)) }, label = { Text("Faltei") })
    }
}

@Composable
fun DialogoHorario(inicial: Horario, fechar: () -> Unit, salvar: (Horario) -> Unit, excluir: (() -> Unit)?) {
    var dia by remember { mutableStateOf(inicial.diaSemana) }
    var inicio by remember { mutableStateOf(hora(inicial.inicio)) }
    var fim by remember { mutableStateOf(hora(inicial.fim)) }
    var sala by remember { mutableStateOf(inicial.sala) }
    var unidades by remember { mutableStateOf(inicial.unidades.toString()) }
    var vigIni by remember { mutableStateOf(inicial.vigenciaInicio.format(DATA_LONGA)) }
    var vigFim by remember { mutableStateOf(inicial.vigenciaFim.format(DATA_LONGA)) }
    val hIni = lerHora(inicio)
    val hFim = lerHora(fim)
    val dIni = lerData(vigIni)
    val dFim = lerData(vigFim)
    val un = unidades.toIntOrNull()?.takeIf { it > 0 }
    val valido = hIni != null && hFim != null && hFim > hIni && dIni != null && dFim != null && dFim >= dIni && un != null

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial.id == 0L) "Novo horário" else "Editar horário") },
        text = {
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val dias = DayOfWeek.entries.take(6)
                Escolha("Dia da semana", nomeDia(dia), dias.map(::nomeDia)) { dia = dias[it] }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(inicio, {
                        inicio = it
                        val a = lerHora(it); val b = lerHora(fim)
                        if (a != null && b != null && b > a) unidades = Horario.unidadesSugeridas(a, b).toString()
                    }, label = { Text("Início (HH:mm)") }, isError = hIni == null, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(fim, {
                        fim = it
                        val a = lerHora(inicio); val b = lerHora(it)
                        if (a != null && b != null && b > a) unidades = Horario.unidadesSugeridas(a, b).toString()
                    }, label = { Text("Fim (HH:mm)") }, isError = hFim == null || (hIni != null && hFim <= hIni), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(sala, { sala = it }, label = { Text("Sala") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    unidades, { unidades = it.filter(Char::isDigit) }, label = { Text("Faltas por encontro (horas-aula)") },
                    supportingText = { Text("Quanto uma ausência neste horário conta. Sugestão: 1 por hora de aula.") },
                    isError = un == null, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(vigIni, { vigIni = it }, label = { Text("Vale de") }, isError = dIni == null, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(vigFim, { vigFim = it }, label = { Text("Até") }, isError = dFim == null || (dIni != null && dFim < dIni), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(
                    "As aulas deste horário são geradas como previstas, pulando feriados. Nenhuma conta como realizada até você registrar.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (excluir != null) TextButton(onClick = excluir) { Text("Excluir horário (mantém as aulas já registradas)") }
            }
        },
        confirmButton = {
            TextButton(enabled = valido, onClick = {
                salvar(inicial.copy(diaSemana = dia, inicio = hIni!!, fim = hFim!!, sala = sala.trim(), unidades = un!!, vigenciaInicio = dIni!!, vigenciaFim = dFim!!))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}

/** Corrigir qualquer registro depois, inclusive aulas extras e reposições. */
@Composable
fun DialogoAula(inicial: Aula, fechar: () -> Unit, salvar: (Aula) -> Unit, excluir: (() -> Unit)?) {
    var data by remember { mutableStateOf(inicial.data.format(DATA_LONGA)) }
    var inicio by remember { mutableStateOf(hora(inicial.inicio)) }
    var fim by remember { mutableStateOf(hora(inicial.fim)) }
    var unidades by remember { mutableStateOf(inicial.unidades.toString()) }
    var tipo by remember { mutableStateOf(inicial.tipo) }
    var naoHouve by remember { mutableStateOf(inicial.estado == EstadoAula.NAO_ACONTECEU || inicial.estado == EstadoAula.CANCELADA) }
    var faltei by remember { mutableStateOf(MotorFrequencia.faltaRegistrada(inicial.info())) }
    val d = lerData(data)
    val hIni = lerHora(inicio)
    val hFim = lerHora(fim)
    val un = unidades.toIntOrNull()?.takeIf { it > 0 }
    val avulsa = inicial.horarioId == null
    val valido = d != null && hIni != null && hFim != null && hFim > hIni && un != null

    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial.id == 0L) "Aula extra ou reposição" else "Aula") },
        text = {
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (avulsa) {
                    val tipos = listOf(TipoAula.EXTRA, TipoAula.REPOSICAO)
                    Escolha("Tipo", tipo.rotulo, tipos.map { it.rotulo }) { tipo = tipos[it] }
                }
                OutlinedTextField(data, { data = it }, label = { Text("Data (dd/mm/aaaa)") }, isError = d == null, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(inicio, { inicio = it }, label = { Text("Início") }, isError = hIni == null, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(fim, { fim = it }, label = { Text("Fim") }, isError = hFim == null, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(unidades, { unidades = it.filter(Char::isDigit) }, label = { Text("Horas") }, isError = un == null, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = faltei, onCheckedChange = { faltei = it; if (it) naoHouve = false })
                    Text("Faltei")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = naoHouve, onCheckedChange = { naoHouve = it; if (it) faltei = false })
                    Text("Não houve aula (não conta)")
                }
                if (excluir != null) TextButton(onClick = excluir) { Text("Excluir esta aula") }
            }
        },
        confirmButton = {
            TextButton(enabled = valido, onClick = {
                val base = inicial.copy(data = d!!, inicio = hIni!!, fim = hFim!!, unidades = un!!, tipo = tipo)
                salvar(
                    when {
                        naoHouve -> base.copy(estado = EstadoAula.NAO_ACONTECEU, participei = null, chamada = null, faltaManual = null)
                        else -> marcarFalta(base, faltei)
                    },
                )
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}
