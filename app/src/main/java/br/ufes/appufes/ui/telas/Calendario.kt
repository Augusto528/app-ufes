package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Aba Calendários, igual no celular e no PC: o mês com os eventos da UFES e as próximas datas. */
@Composable
fun TelaCalendarios() {
    var tudo by rememberSaveable { mutableStateOf(false) }
    val hoje = LocalDate.now()
    PaginaCurso { largo ->
        item { CabecalhoTela("Calendários", "Calendário acadêmico da UFES") { BotaoNeutro({ tudo = !tudo }) { Text(if (tudo) "Ver menos" else "Ver tudo") } } }
        item { MesUfes(hoje, largo) }
        item {
            CardApp {
                Text("Próximas datas", style = MaterialTheme.typography.titleMedium)
                CalendarioUfes.proximos(hoje, if (tudo) 40 else 5).forEachIndexed { i, ev -> LinhaCalendario(ev, hoje, destaque = i == 0) }
                Text("Fonte: Res. CEPE 139/2025 com alterações e Res. CEPE 173/2026", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Folga() }
    }
}

/** Fundo, largura e margens das abas do curso. O conteúdo recebe se a tela é larga. */
@Composable
fun PaginaCurso(conteudo: LazyListScope.(largo: Boolean) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.TopCenter) {
        val largo = maxWidth >= 700.dp
        LazyColumn(
            Modifier.widthIn(max = 1040.dp).fillMaxWidth().statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = if (largo) 32.dp else 16.dp, vertical = if (largo) 28.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { conteudo(largo) }
    }
}

private fun corEvento(t: CalendarioUfes.Tipo): Color = when (t) {
    CalendarioUfes.Tipo.PROVAS -> Etiquetas.vermelho
    CalendarioUfes.Tipo.FERIADO -> Etiquetas.amarelo
    CalendarioUfes.Tipo.RECESSO -> Etiquetas.laranja
    CalendarioUfes.Tipo.PRAZO -> Etiquetas.azul
    CalendarioUfes.Tipo.SEMESTRE -> Etiquetas.verde
}

/** Pista de cada evento, para dois que se cruzam nunca ficarem um sobre o outro. */
private fun pistas(eventos: List<CalendarioUfes.Evento>): List<Pair<CalendarioUfes.Evento, Int>> {
    val fimDaPista = mutableListOf<LocalDate>()
    return eventos.sortedWith(compareBy<CalendarioUfes.Evento> { it.inicio }.thenByDescending { it.fim }).map { e ->
        val livre = fimDaPista.indexOfFirst { it < e.inicio }
        if (livre >= 0) { fimDaPista[livre] = e.fim; e to livre } else { fimDaPista += e.fim; e to fimDaPista.lastIndex }
    }
}

/** Mês em que um evento de vários dias é um risco contínuo na cor dele; no PC o risco leva o nome. */
@Composable
private fun MesUfes(hoje: LocalDate, largo: Boolean) {
    val c = MaterialTheme.colorScheme
    var mes by remember { mutableStateOf(YearMonth.from(hoje)) }
    var escolhido by remember { mutableStateOf<LocalDate?>(hoje) }
    fun ir(m: YearMonth) { mes = m; escolhido = hoje.takeIf { YearMonth.from(it) == m } }
    val doMes = remember(mes) { pistas(CalendarioUfes.eventos.filter { it.inicio <= mes.atEndOfMonth() && it.fim >= mes.atDay(1) }) }
    val alturaRisco = if (largo) 20.dp else 5.dp
    val passo = alturaRisco + if (largo) 4.dp else 5.dp
    val topo = if (largo) 32.dp else 30.dp
    val alturaDia = maxOf(if (largo) 84.dp else 52.dp, topo + passo * ((doMes.maxOfOrNull { it.second } ?: 0) + 1) + 2.dp)
    CardApp {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(mes.month.getDisplayName(TextStyle.FULL, PT_BR).replaceFirstChar { it.uppercase() } + " de ${mes.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontSize = 18.sp)
            BotaoMes("‹", "Mês anterior") { ir(mes.minusMonths(1)) }
            BotaoMes("Hoje", "Voltar para hoje") { ir(YearMonth.from(hoje)) }
            BotaoMes("›", "Próximo mês") { ir(mes.plusMonths(1)) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach {
                    Text(it, Modifier.weight(1f).padding(vertical = 2.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            val vazios = mes.atDay(1).dayOfWeek.value % 7
            (List<LocalDate?>(vazios) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }).chunked(7).forEach { s ->
                val semana = s + List(7 - s.size) { null }
                BoxWithConstraints(Modifier.fillMaxWidth().height(alturaDia)) {
                    val passoDia = (maxWidth - 24.dp) / 7 + 4.dp
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        semana.forEach { dia ->
                            if (dia == null) Spacer(Modifier.weight(1f))
                            else {
                                val delas = doMes.filter { (e, _) -> dia >= e.inicio && dia <= e.fim }.map { it.first }
                                val semAula = delas.any { it.tipo == CalendarioUfes.Tipo.FERIADO || it.tipo == CalendarioUfes.Tipo.RECESSO }
                                Box(
                                    Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.small).background(c.surfaceContainerHigh)
                                        .let { m -> if (semAula) m.hachura(c.onSurface.copy(alpha = 0.07f)) else m }
                                        .let { m -> if (dia == escolhido) m.border(2.dp, c.onSurface, MaterialTheme.shapes.small) else m }
                                        .clickable { escolhido = dia }.semantics(mergeDescendants = true) { contentDescription = "${dia.dayOfMonth}" + delas.joinToString("") { ", ${it.nome}" } }
                                        .padding(if (largo) 6.dp else 4.dp),
                                ) {
                                    Text("${dia.dayOfMonth}", if (dia == hoje) Modifier.background(c.primary, CircleShape).padding(horizontal = 7.dp) else Modifier.padding(horizontal = 3.dp),
                                        style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if (dia == hoje) c.onPrimary else c.onSurface)
                                }
                            }
                        }
                    }
                    val primeiro = semana.first { it != null }!!
                    val ultimo = semana.last { it != null }!!
                    doMes.filter { (e, _) -> e.inicio <= ultimo && e.fim >= primeiro }.forEach { (e, pista) ->
                        val de = semana.indexOf(maxOf(e.inicio, primeiro))
                        val ate = semana.indexOf(minOf(e.fim, ultimo))
                        // Continua na semana de antes ou na de depois: encosta na borda e perde o canto redondo.
                        val vem = e.inicio < primeiro
                        val vai = e.fim > ultimo
                        val margem = if (largo) 5.dp else 6.dp
                        val umDia = !largo && e.inicio == e.fim
                        val x = passoDia * de + if (vem) 0.dp else margem
                        val fim = passoDia * ate + (passoDia - 4.dp) - if (vai) 0.dp else margem
                        val raio = if (largo) 6.dp else 3.dp
                        val cor = corEvento(e.tipo)
                        Box(
                            Modifier.offset(x + if (umDia) 1.dp else 0.dp, topo + passo * pista - if (umDia) 1.dp else 0.dp).width(if (umDia) 7.dp else fim - x).height(if (umDia) 7.dp else alturaRisco)
                                .clip(if (umDia) CircleShape else RoundedCornerShape(topStart = if (vem) 0.dp else raio, bottomStart = if (vem) 0.dp else raio, topEnd = if (vai) 0.dp else raio, bottomEnd = if (vai) 0.dp else raio))
                                .background(if (largo) cor.copy(alpha = 0.32f).compositeOver(c.surfaceContainer) else cor),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (largo) Text(e.nome, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        escolhido?.let { dia ->
            HorizontalDivider(color = c.outlineVariant)
            Text(dia.format(DIA_POR_EXTENSO).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            val delas = doMes.map { it.first }.filter { dia >= it.inicio && dia <= it.fim }
            if (delas.isEmpty()) Text("Nenhuma data da UFES neste dia.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            delas.forEach { LinhaCalendario(it, hoje, destaque = false, periodo = true) }
        }
    }
}

private val DIA_POR_EXTENSO = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", PT_BR)
private val DIA_MES = DateTimeFormatter.ofPattern("dd/MM")

/** Linha do calendário: chip com dia grande e mês, ícone por tipo e o nome. */
@Composable
fun LinhaCalendario(ev: CalendarioUfes.Evento, hoje: LocalDate, destaque: Boolean, periodo: Boolean = false) {
    val icone = when (ev.tipo) {
        CalendarioUfes.Tipo.PROVAS -> Icons.Outlined.Quiz
        CalendarioUfes.Tipo.FERIADO -> Icons.Outlined.Celebration
        CalendarioUfes.Tipo.RECESSO -> Icons.Outlined.BeachAccess
        CalendarioUfes.Tipo.PRAZO -> Icons.Outlined.Schedule
        CalendarioUfes.Tipo.SEMESTRE -> Icons.Outlined.School
    }
    val cor = corEvento(ev.tipo)
    val agora = !ev.inicio.isAfter(hoje) && !ev.fim.isBefore(hoje)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.width(52.dp).clip(MaterialTheme.shapes.medium).background(if (destaque || agora && !periodo) cor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${ev.inicio.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = if (destaque || agora && !periodo) cor else MaterialTheme.colorScheme.onSurface)
            Text(ev.inicio.month.getDisplayName(TextStyle.SHORT, PT_BR).trimEnd('.').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(ev.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = if (destaque) FontWeight.Bold else FontWeight.Normal)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icone, null, tint = cor, modifier = Modifier.size(14.dp))
                Text(
                    when {
                        periodo -> ev.inicio.format(DIA_MES) + if (ev.fim != ev.inicio) " a ${ev.fim.format(DIA_MES)}" else ""
                        agora -> "agora" + if (ev.fim != ev.inicio) " · até ${ev.fim.format(DATA_CURTA)}" else ""
                        ev.fim != ev.inicio -> "até ${ev.fim.format(DATA_CURTA)}"
                        else -> "em ${plural(java.time.temporal.ChronoUnit.DAYS.between(hoje, ev.inicio).toInt(), "dia")}"
                    },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
