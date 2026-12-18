package br.ufes.appufes.ui.telas

import androidx.compose.material3.Button

import androidx.compose.material3.Icon

import androidx.compose.material.icons.outlined.School

import androidx.compose.material.icons.outlined.Schedule

import androidx.compose.material.icons.outlined.BeachAccess

import androidx.compose.material.icons.outlined.Celebration

import androidx.compose.material.icons.outlined.Quiz

import androidx.compose.material.icons.outlined.WorkspacePremium

import androidx.compose.material.icons.outlined.EditCalendar

import androidx.compose.material.icons.Icons

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.layout.width

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.foundation.background

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.AtividadeComplementar
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.PlanoMatricula
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.AtividadesComplementares
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import br.ufes.appufes.dominio.CatalogoCurso
import java.time.LocalDate
import br.ufes.appufes.dominio.CatalogoCurso.Acesso
import br.ufes.appufes.dominio.Planejador
import br.ufes.appufes.ui.Anexos
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.launch

/** Aba Curso: planejador de matrícula e horas complementares. */
@Composable
fun TelaCurso(banco: BancoApp) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val extras = banco.extras()
    val minhas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val marcadas by banco.historico().concluidas().collectAsState(initial = emptyList())
    val plano by extras.planoMatricula().collectAsState(initial = emptyList())
    val atividades by extras.atividades().collectAsState(initial = emptyList())
    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)
    var escolhendo by remember { mutableStateOf(false) }
    var editandoHorario by remember { mutableStateOf<PlanoMatricula?>(null) }
    var atividade by remember { mutableStateOf<AtividadeComplementar?>(null) }

    val itens = plano.mapNotNull { p -> CatalogoCurso.itens.firstOrNull { it.nome == p.nome }?.let { p to it } }
    val conflitos = Planejador.conflitos(plano.associate { it.nome to (Planejador.ler(it.horarios) ?: emptyList()) })

    var verTudo by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().fundoTela(Etiquetas.azul), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxWidth().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TituloTela("Curso", CatalogoCurso.atual.rotulo) }
            item { CardProgressoCurso(concluidas, cursando) }
            item { TituloSecao("Calendário acadêmico") { TextButton(onClick = { verTudo = !verTudo }) { Text(if (verTudo) "Ver menos" else "Ver tudo") } } }
            item {
                val hoje = LocalDate.now()
                CardApp {
                    CalendarioUfes.proximos(hoje, if (verTudo) 40 else 5).forEachIndexed { i, ev -> LinhaCalendario(ev, hoje, destaque = i == 0) }
                    Text(
                        "Fonte: Res. CEPE 139/2025 com alterações e Res. CEPE 173/2026",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { TituloSecao("Próxima matrícula") { TextButton(onClick = { escolhendo = true }) { Text("Adicionar") } } }
            item {
                CardApp {
                    if (itens.isEmpty()) EstadoVazio(Icons.Outlined.EditCalendar, "Monte o plano do próximo semestre e veja choques de horário.") {
                        Button(onClick = { escolhendo = true }) { Text("Escolher matérias") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            NumeroGrande("${itens.size}", if (itens.size == 1) "matéria" else "matérias", modifier = Modifier.weight(1f))
                            NumeroGrande("${itens.sumOf { it.second.creditos }}", "créditos", modifier = Modifier.weight(1f))
                            NumeroGrande("${itens.sumOf { it.second.cargaHoraria }} h", "carga", modifier = Modifier.weight(1f))
                        }
                        conflitos.forEach { (a, b) -> Etiqueta("Choque: $a × $b", Etiquetas.vermelho) }
                        itens.forEach { (p, item) ->
                            val (acesso, faltam) = CatalogoCurso.acesso(item, concluidas, cursando)
                            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { editandoHorario = p }.padding(vertical = 6.dp)) {
                                Text(item.nome, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOfNotNull(plural(item.creditos, "crédito"), if (item.optativa) "optativa" else "obrigatória",
                                        p.horarios.ifBlank { "toque para pôr o horário" }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (acesso == Acesso.TRAVADO) Text("Falta: " + faltam.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Etiquetas.vermelho)
                            }
                        }
                    }
                }
            }
            item { TituloSecao("Horas complementares") { TextButton(onClick = { atividade = AtividadeComplementar(descricao = "", horas = 0) }) { Text("Registrar") } } }
            item {
                val r = AtividadesComplementares.resumo(atividades.map { it.categoria to it.horas })
                CardApp {
                    Row(verticalAlignment = Alignment.Bottom) {
                        NumeroGrande("${r.contam} h", "de ${AtividadesComplementares.MINIMO} h exigidas", if (r.faltam == 0) Etiquetas.verde else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        Text(if (r.faltam > 0) "faltam ${r.faltam} h" else "mínimo cumprido", style = MaterialTheme.typography.labelLarge, color = if (r.faltam == 0) Etiquetas.verde else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BarraProgresso(r.contam / AtividadesComplementares.MINIMO.toFloat(), if (r.faltam == 0) Etiquetas.verde else MaterialTheme.colorScheme.primary, altura = 10)
                    r.eixos.forEach { e ->
                        Text(
                            "${e.eixo.rotulo}: ${e.registradas} h" + if (e.registradas > e.contam) " (contam ${e.contam}, máximo ${AtividadesComplementares.MAXIMO_EIXO} h por eixo)" else " de até ${AtividadesComplementares.MAXIMO_EIXO} h",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (e.registradas > e.contam) Etiquetas.amarelo else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (r.semTipo > 0) Text("${r.semTipo} h sem tipo do PPC ficam fora da conta. Toque na atividade e escolha o tipo.", style = MaterialTheme.typography.bodySmall, color = Etiquetas.amarelo)
                    atividades.forEach { a ->
                        val tipo = AtividadesComplementares.tipo(a.categoria)
                        Column(Modifier.fillMaxWidth().clickable { atividade = a }.padding(vertical = 6.dp)) {
                            Text("${a.descricao} · ${a.horas} h", fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(tipo?.let { "${it.eixo.rotulo} · ${it.nome}" } ?: a.categoria.ifBlank { "sem tipo" }, a.data?.format(DATA_LONGA), if (a.arquivo.isNotBlank()) "certificado anexado" else null).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (atividades.isEmpty()) EstadoVazio(Icons.Outlined.WorkspacePremium, "Registre palestras, monitoria, IC, extensão e outras atividades.") {
                        Button(onClick = { atividade = AtividadeComplementar(descricao = "", horas = 0) }) { Text("Registrar atividade") }
                    }
                    Text("Regras do PPC ${CatalogoCurso.atual.ppc}: mínimo de ${AtividadesComplementares.MINIMO} h, até ${AtividadesComplementares.MAXIMO_EIXO} h por eixo. O registro oficial é pelo e-mail da coordenação.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { TituloSecao("Desempenho") }
            item { PainelDesempenho(banco) }
            item { PainelMetaCr(banco, itens.sumOf { it.second.creditos }) }
            item { PainelExportar(banco) }
            item { Folga() }
        }
    }

    if (escolhendo) {
        val jaNoPlano = plano.map { it.nome }.toSet()
        val opcoes = CatalogoCurso.itens.filter { it.nome !in concluidas && it.nome !in cursando && it.nome !in jaNoPlano }
            .map { it to CatalogoCurso.acesso(it, concluidas, cursando).first }
            .sortedWith(compareBy({ it.second.ordinal }, { it.first.periodo ?: 99 }, { it.first.nome }))
        AlertDialog(
            onDismissRequest = { escolhendo = false },
            title = { Text("Adicionar ao plano") },
            text = {
                Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    opcoes.forEach { (item, acesso) ->
                        Row(Modifier.fillMaxWidth().clickable {
                            escolhendo = false
                            escopo.launch { extras.salvarNoPlano(PlanoMatricula(item.nome)) }
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.nome)
                                Text("${item.creditos} cr · " + (item.periodo?.let { "${it}º período" } ?: "optativa"), style = MaterialTheme.typography.bodySmall)
                            }
                            Etiqueta(acesso.rotulo, when (acesso) { Acesso.PODE -> Etiquetas.verde; Acesso.APOS_SEMESTRE -> Etiquetas.amarelo; Acesso.TRAVADO -> Etiquetas.vermelho })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolhendo = false }) { Text("Fechar") } },
        )
    }

    editandoHorario?.let { p ->
        var texto by remember(p.nome) { mutableStateOf(p.horarios) }
        val valido = texto.isBlank() || Planejador.ler(texto) != null
        AlertDialog(
            onDismissRequest = { editandoHorario = null },
            title = { Text(p.nome) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(texto, { texto = it }, label = { Text("Horários (ex.: SEG 8-10; QUA 8-10)") }, isError = !valido, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = { editandoHorario = null; escopo.launch { extras.tirarDoPlano(p) } }) { Text("Tirar do plano") }
                }
            },
            confirmButton = {
                TextButton(enabled = valido, onClick = {
                    editandoHorario = null
                    escopo.launch { extras.salvarNoPlano(p.copy(horarios = Planejador.ler(texto)?.let(Planejador::escrever).orEmpty())) }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editandoHorario = null }) { Text("Cancelar") } },
        )
    }

    atividade?.let { a ->
        var descricao by remember(a.id) { mutableStateOf(a.descricao) }
        var categoria by remember(a.id) { mutableStateOf(a.categoria) }
        var horas by remember(a.id) { mutableStateOf(if (a.horas > 0) a.horas.toString() else "") }
        var data by remember(a.id) { mutableStateOf(a.data?.format(DATA_LONGA) ?: "") }
        var arquivo by remember(a.id) { mutableStateOf(a.arquivo) }
        val anexar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) runCatching { Anexos.copiar(ctx, uri) }.onSuccess { arquivo = it }
        }
        val h = horas.trim().toIntOrNull()?.takeIf { it > 0 }
        val dataOk = data.isBlank() || lerData(data) != null
        AlertDialog(
            onDismissRequest = { atividade = null },
            title = { Text(if (a.id == 0L) "Nova atividade" else "Atividade") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição") }, modifier = Modifier.fillMaxWidth())
                    var abrirTipos by remember { mutableStateOf(false) }
                    val tipoAtual = AtividadesComplementares.tipo(categoria)
                    Box {
                        OutlinedButton(onClick = { abrirTipos = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tipoAtual?.let { "${it.eixo.rotulo} · ${it.nome}" } ?: "Escolher o tipo (tabela do PPC)", maxLines = 2)
                        }
                        DropdownMenu(abrirTipos, { abrirTipos = false }) {
                            AtividadesComplementares.tipos.forEach { t ->
                                DropdownMenuItem(text = { Text("${t.eixo.rotulo} · ${t.nome}") }, onClick = { categoria = t.codigo; abrirTipos = false })
                            }
                        }
                    }
                    tipoAtual?.let { Text("Na tabela do PPC: ${it.ch} h (${it.codigo}). Use as horas do seu certificado.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    OutlinedTextField(horas, { horas = it }, label = { Text("Horas") }, isError = horas.isNotBlank() && h == null, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(data, { data = it }, label = { Text("Data (dd/mm/aaaa, opcional)") }, isError = !dataOk, modifier = Modifier.fillMaxWidth())
                    Row {
                        TextButton(onClick = { anexar.launch(arrayOf("application/pdf", "image/*")) }) { Text(if (arquivo.isBlank()) "Anexar certificado" else "Trocar certificado") }
                        if (arquivo.isNotBlank()) TextButton(onClick = { Anexos.abrir(ctx, arquivo) }) { Text("Abrir") }
                    }
                    if (a.id != 0L) TextButton(onClick = {
                        atividade = null
                        escopo.launch { extras.excluirAtividade(a); Anexos.apagar(ctx, a.arquivo) }
                    }) { Text("Excluir") }
                }
            },
            confirmButton = {
                TextButton(enabled = descricao.isNotBlank() && h != null && dataOk, onClick = {
                    atividade = null
                    val nova = a.copy(descricao = descricao.trim(), categoria = categoria.trim(), horas = h!!, data = lerData(data), arquivo = arquivo)
                    escopo.launch {
                        if (a.id == 0L) extras.inserirAtividade(nova) else extras.atualizarAtividade(nova)
                        if (a.arquivo.isNotBlank() && a.arquivo != arquivo) Anexos.apagar(ctx, a.arquivo)
                    }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { atividade = null }) { Text("Cancelar") } },
        )
    }
}

/** Linha do calendário: chip com dia grande e mês, ícone por tipo e o nome. */
@Composable
private fun LinhaCalendario(ev: CalendarioUfes.Evento, hoje: LocalDate, destaque: Boolean) {
    val (icone, cor) = when (ev.tipo) {
        CalendarioUfes.Tipo.PROVAS -> Icons.Outlined.Quiz to Etiquetas.vermelho
        CalendarioUfes.Tipo.FERIADO -> Icons.Outlined.Celebration to Etiquetas.amarelo
        CalendarioUfes.Tipo.RECESSO -> Icons.Outlined.BeachAccess to Etiquetas.laranja
        CalendarioUfes.Tipo.PRAZO -> Icons.Outlined.Schedule to Etiquetas.azul
        CalendarioUfes.Tipo.SEMESTRE -> Icons.Outlined.School to Etiquetas.verde
    }
    val agora = !ev.inicio.isAfter(hoje) && !ev.fim.isBefore(hoje)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.width(52.dp).clip(MaterialTheme.shapes.medium).background(if (destaque || agora) cor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${ev.inicio.dayOfMonth}", style = MaterialTheme.typography.titleLarge, color = if (destaque || agora) cor else MaterialTheme.colorScheme.onSurface)
            Text(ev.inicio.month.getDisplayName(java.time.format.TextStyle.SHORT, PT_BR).trimEnd('.').uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(ev.nome, style = MaterialTheme.typography.bodyMedium, fontWeight = if (destaque) FontWeight.Bold else FontWeight.Normal)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icone, null, tint = cor, modifier = Modifier.size(14.dp))
                Text(
                    when {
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
