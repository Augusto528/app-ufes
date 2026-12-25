@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package br.ufes.appufes.ui.telas

import br.ufes.appufes.data.BackupDrive

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.clickable

import androidx.compose.foundation.border

import androidx.compose.foundation.background

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.FlowRow

import androidx.compose.material.icons.outlined.Palette

import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.IosShare

import androidx.compose.material.icons.outlined.Backup

import androidx.compose.material.icons.outlined.AutoAwesome

import androidx.compose.material.icons.outlined.Category

import androidx.compose.material.icons.outlined.Widgets

import androidx.compose.material.icons.outlined.EventBusy

import androidx.compose.material.icons.outlined.NotificationsActive

import androidx.compose.material.icons.outlined.MarkEmailUnread

import androidx.compose.material.icons.outlined.CalendarMonth

import androidx.compose.material.icons.outlined.CloudSync

import androidx.compose.material.icons.Icons

import androidx.compose.foundation.layout.fillMaxSize

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.outlined.School
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.MainActivity
import br.ufes.appufes.data.Backup
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import br.ufes.appufes.ui.Ajustes
import br.ufes.appufes.ui.ConfigWidget
import br.ufes.appufes.ui.EscolhaItensWidget
import br.ufes.appufes.ui.WidgetResumo
import br.ufes.appufes.ui.ContaGoogle
import br.ufes.appufes.ui.SyncUi
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.Agenda
import br.ufes.appufes.data.TrabalhoLembretes
import android.Manifest
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.system.exitProcess

@Composable
fun TelaAjustes(app: AppUfes) {
    val backup = app.backup
    val banco = app.banco
    var disciplinas by remember { mutableStateOf<List<Disciplina>>(emptyList()) }
    LaunchedEffect(Unit) { disciplinas = banco.disciplinas().todas() }
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val avisos = remember { SnackbarHostState() }
    var restaurarDe by remember { mutableStateOf<Uri?>(null) }
    var restaurando by remember { mutableStateOf(false) }
    var falhaRestaurar by remember { mutableStateOf<ResultadoImportacao?>(null) }
    var lembretes by remember { mutableStateOf(TrabalhoLembretes.ativo(ctx)) }
    var widgetItens by remember { mutableStateOf(ConfigWidget.padrao(ctx)) }
    var syncAtivo by remember { mutableStateOf(app.sincronizador.ativo) }
    var gmailLiberado by remember {
        val p = ctx.getSharedPreferences("email_notas", Context.MODE_PRIVATE)
        mutableStateOf(GMAIL_DISPONIVEL && (p.getBoolean("liberado", false) || !p.getString("email", null).isNullOrBlank())) // quem já usava continua vendo
    }
    var toquesVersao by remember { mutableIntStateOf(0) }
    val conectar = ContaGoogle.conectar { r ->
        r.onSuccess { token ->
            app.sincronizador.ativo = true; syncAtivo = true; app.sincronizador.esquecerConta()
            escopo.launch { SyncUi.rodar(app, token, manual = true) }
        }.onFailure { SyncUi.aviso = "Não deu para conectar: ${it.message}. Confira o cadastro no Google Cloud (pacote e SHA-1)." }
    }
    var backupAuto by remember { mutableStateOf(BackupDrive.ativo(ctx)) }
    var ultimoBackup by remember { mutableStateOf(BackupDrive.ultimo(ctx)) }
    var copiasDrive by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var restaurarDrive by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun backupAgora(token: String) = escopo.launch {
        val r = runCatching { withContext(Dispatchers.IO) { BackupDrive.fazer(app, token) } }
        ultimoBackup = BackupDrive.ultimo(ctx)
        avisos.showSnackbar(if (r.isSuccess) "Cópia enviada ao Drive." else "Falha no backup: ${r.exceptionOrNull()?.message}")
    }
    val conectarBackup = ContaGoogle.conectar { r ->
        r.onSuccess { token -> BackupDrive.mudar(ctx, true); backupAuto = true; backupAgora(token) }
            .onFailure { escopo.launch { avisos.showSnackbar("Não deu para conectar ao Drive: ${it.message}") } }
    }
    var agendaId by remember { mutableStateOf(Agenda.calendarioEscolhido(ctx)) }
    var tiposAgenda by remember { mutableStateOf(Agenda.tipos(ctx)) }
    var calendarios by remember { mutableStateOf(Agenda.calendarios(ctx)) }
    val pedirAgenda = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        calendarios = Agenda.calendarios(ctx)
        if (!Agenda.temPermissao(ctx)) escopo.launch { avisos.showSnackbar("Sem permissão de agenda.") }
    }
    var verVersoes by remember { mutableStateOf(false) }
    if (verVersoes) DialogoVersoes(app) { verVersoes = false }
    val versao = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) escopo.launch {
            val r = runCatching { withContext(Dispatchers.IO) { backup.exportar(uri) } }
            avisos.showSnackbar(if (r.isSuccess) "Backup salvo." else "Falha ao salvar: ${r.exceptionOrNull()?.message}")
        }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restaurarDe = uri }

    Scaffold(snackbarHost = { SnackbarHost(avisos) }) { pad ->
        Column(
            Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).padding(pad).verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 720.dp).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TituloTela("Ajustes")
            MarcaUfes(Ajustes.marca, Modifier.align(Alignment.CenterHorizontally).height(112.dp))

            TituloGrupo("Sincronização e backup")
            Secao("Sincronizar aparelhos (Google Drive)", if (syncAtivo) "ligada" + (app.sincronizador.ultimaVez?.let { " · última $it" } ?: "") else "desligada", icone = Icons.Outlined.CloudSync, cor = br.ufes.appufes.ui.theme.Etiquetas.verde) {
                Text(
                    "Guarda uma cópia dos seus dados numa pasta oculta do app no seu Google Drive e mantém celular e tablet iguais. " +
                        "É automática: com o app aberto, envia cada mudança em poucos segundos e confere o Drive a cada 20 s, " +
                        "então o outro aparelho se atualiza sozinho. Se os dois mudarem ao mesmo tempo, vale a mudança mais recente. Sem internet, tudo continua funcionando e sincroniza depois.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!syncAtivo) {
                    Button(onClick = { conectar(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Conectar Google Drive") }
                } else {
                    Button(enabled = !SyncUi.rodando, onClick = {
                        escopo.launch { SyncUi.rodar(app, runCatching { ContaGoogle.tokenSilencioso(app) }.getOrNull(), manual = true) }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (SyncUi.rodando) "Sincronizando…" else "Sincronizar agora") }
                    app.sincronizador.diagnostico?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text("Se um aparelho ficou diferente, escolha qual está certo. A versão substituída fica guardada no aparelho.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    fun forcar(e: br.ufes.appufes.data.Sincronizador.Escolha) = escopo.launch {
                        SyncUi.rodar(app, runCatching { ContaGoogle.tokenSilencioso(app) }.getOrNull(), manual = true, escolha = e)
                    }
                    TextButton(enabled = !SyncUi.rodando, onClick = { forcar(br.ufes.appufes.data.Sincronizador.Escolha.USAR_DRIVE) }) { Text("Este está errado: trazer do Drive") }
                    TextButton(enabled = !SyncUi.rodando, onClick = { forcar(br.ufes.appufes.data.Sincronizador.Escolha.MANTER_ESTE) }) { Text("Este está certo: enviar para o Drive") }
                    TextButton(onClick = { verVersoes = true }) { Text("Versões anteriores (voltar no tempo)") }
                    TextButton(onClick = { conectar(ctx) }) { Text("Conectar Google Drive de novo") }
                    TextButton(onClick = { app.sincronizador.ativo = false; syncAtivo = false }) { Text("Desligar sincronização") }
                }
            }
            Secao("Backup", if (backupAuto) "semanal no Drive ligado" else "salvar ou restaurar", icone = Icons.Outlined.Backup, cor = br.ufes.appufes.ui.theme.Etiquetas.verde) {
                Text(
                    "Salva todos os seus dados em um único arquivo, que você pode guardar no Drive ou no computador e restaurar em outro aparelho.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = { exportar.launch("ufes-backup-${LocalDate.now()}.db") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Salvar backup")
                }
                BotaoNeutro(onClick = { importar.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Restaurar backup")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Backup semanal no Drive", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Uma cópia por semana na pasta oculta do app, guardando as 4 últimas. Independe da sincronização." +
                                (ultimoBackup?.let { " Última: ${LocalDate.parse(it).format(DATA_LONGA)}." } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(backupAuto, { liga ->
                        if (!liga) { BackupDrive.mudar(ctx, false); backupAuto = false }
                        else escopo.launch {
                            val token = runCatching { ContaGoogle.tokenSilencioso(ctx) }.getOrNull()
                            if (token == null) conectarBackup(ctx)
                            else { BackupDrive.mudar(ctx, true); backupAuto = true; backupAgora(token) }
                        }
                    })
                }
                if (backupAuto) Row {
                    TextButton(onClick = {
                        escopo.launch { runCatching { ContaGoogle.tokenSilencioso(ctx) }.getOrNull()?.let { backupAgora(it) } ?: conectarBackup(ctx) }
                    }) { Text("Fazer agora") }
                    TextButton(onClick = {
                        escopo.launch {
                            val token = runCatching { ContaGoogle.tokenSilencioso(ctx) }.getOrNull()
                            if (token == null) { conectarBackup(ctx); return@launch }
                            val r = runCatching { withContext(Dispatchers.IO) { BackupDrive.listar(token) } }
                            r.onSuccess { copiasDrive = it }.onFailure { avisos.showSnackbar("Falha ao listar: ${it.message}") }
                        }
                    }) { Text("Ver cópias") }
                }
                copiasDrive?.let { lista ->
                    if (lista.isEmpty()) Text("Nenhuma cópia no Drive ainda.", style = MaterialTheme.typography.bodySmall)
                    lista.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(runCatching { LocalDate.parse(c.second).format(DATA_LONGA) }.getOrDefault(c.second), Modifier.weight(1f))
                            TextButton(onClick = { restaurarDrive = c }) { Text("Restaurar") }
                        }
                    }
                }
            }
            TituloGrupo("Avisos")
            Secao("Lembretes", if (lembretes) "ligados" else "desligados", icone = Icons.Outlined.NotificationsActive, cor = br.ufes.appufes.ui.theme.Etiquetas.amarelo) {
                Text(
                    "Avisa 3 dias e 1 dia antes de cada avaliação com data e sem nota, avisa quando vier uma semana de provas e manda um resumo da semana no domingo. O estudo do dia tem um aviso próprio na Agenda de estudo. Funciona sem internet. " +
                        "No Xiaomi/HyperOS, permita \"Início automático\" e tire a economia de bateria do UFES para os avisos chegarem.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Avisar", modifier = Modifier.weight(1f))
                    Switch(checked = lembretes, onCheckedChange = { lembretes = it; TrabalhoLembretes.mudar(ctx, it) })
                }
            }
            Secao("Frequência", "alerta em ${Ajustes.alertaFaltasPct}% do limite", icone = Icons.Outlined.EventBusy, cor = br.ufes.appufes.ui.theme.Etiquetas.amarelo) {
                Text(
                    "Limite de faltas: 25% da carga horária (frequência mínima de 75%, Regimento Geral da UFES). " +
                        "A matéria pede atenção quando você usa esta parte do limite:",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 70, 80, 90).forEach { pct ->
                        ChipApp(selected = Ajustes.alertaFaltasPct == pct, onClick = { Ajustes.mudarAlertaFaltas(ctx, pct) }, label = { Text("$pct%") })
                    }
                }
                Text("O limite de cada matéria pode ser mudado na edição da matéria.", style = MaterialTheme.typography.bodySmall)
            }
            TituloGrupo("Aparência")
            Secao("Tema e texto", "${Ajustes.tema.rotulo} · ${Ajustes.destaque.rotulo} · texto ${Ajustes.texto.rotulo.lowercase()}", icone = Icons.Outlined.Palette, cor = br.ufes.appufes.ui.theme.Etiquetas.rosa) {
                Text("Tema", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ajustes.Tema.entries.forEach { t -> ChipApp(Ajustes.tema == t, { Ajustes.mudarTema(ctx, t) }, { Text(t.rotulo) }) }
                }
                Text("Cor de destaque", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Ajustes.Destaque.entries.forEach { c ->
                        val cor = androidx.compose.ui.graphics.Color(c.cor)
                        Box(
                            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cor)
                                .border(3.dp, if (Ajustes.destaque == c) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.CircleShape)
                                .clickable { Ajustes.mudarDestaque(ctx, c) }
                                .semantics { contentDescription = c.rotulo },
                        )
                    }
                }
                Text("Marca da UFES", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ajustes.Marca.entries.forEach { m ->
                        ChipApp(Ajustes.marca == m, { Ajustes.mudarMarca(ctx, m) }, { Text(m.rotulo) })
                    }
                }
                Text("O manual da UFES recomenda as assinaturas \"Logo\"; o brasão é oficial, mas o manual sugere evitá-lo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Tamanho do texto", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Ajustes.Texto.entries.forEach { t -> ChipApp(Ajustes.texto == t, { Ajustes.mudarTexto(ctx, t) }, { Text(t.rotulo) }) }
                }
                Text("Aba que abre primeiro", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("materias" to "Matérias", "faltas" to "Faltas", "optativas" to "Planejar", "curso" to "Calendários").forEach { (rota, rotulo) ->
                        ChipApp(Ajustes.abaInicial == rota, { Ajustes.mudarAbaInicial(ctx, rota) }, { Text(rotulo) })
                    }
                }
                Text("No painel de Matérias", style = MaterialTheme.typography.labelLarge)
                listOf(
                    Triple("Card do CR", Ajustes.painelCr) { v: Boolean -> Ajustes.mudarPainel(ctx, cr = v) },
                    Triple("Média, faltas e atenção", Ajustes.painelNumeros) { v: Boolean -> Ajustes.mudarPainel(ctx, numeros = v) },
                    Triple("Próxima avaliação e dia de prova", Ajustes.painelProvas) { v: Boolean -> Ajustes.mudarPainel(ctx, provas = v) },
                ).forEach { (rotulo, ligado, mudar) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(rotulo, Modifier.weight(1f))
                        Switch(ligado, mudar)
                    }
                }
                TextButton(onClick = { Ajustes.mudarTutorial(ctx, false) }) { Text("Ver o tutorial de novo") }
            }
            Secao("Widget", plural(widgetItens.size, "item", "itens"), icone = Icons.Outlined.Widgets, cor = br.ufes.appufes.ui.theme.Etiquetas.rosa) {
                Text(
                    "Escolha o que aparece no widget Resumo da tela inicial. Vale para todos os widgets já colocados; " +
                        "ao colocar um novo, dá para escolher só para ele. Aumente ou diminua o widget segurando-o na tela inicial. " +
                        "Há outros dez, como Aulas de hoje, Faltas e os calendários: segure um espaço vazio da tela inicial e toque em Widgets.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EscolhaItensWidget(widgetItens) {
                    widgetItens = it
                    ConfigWidget.salvarParaTodos(ctx, it)
                    escopo.launch { WidgetResumo.atualizarTodos(ctx) }
                }
            }
            TituloGrupo("Integrações")
            Secao("Google Agenda", calendarios.firstOrNull { it.id == agendaId }?.nome ?: "desligada", icone = Icons.Outlined.CalendarMonth, cor = br.ufes.appufes.ui.theme.Etiquetas.roxo) {
                Text(
                    "Grava numa agenda sua o que você marcar abaixo. Avaliações com data entram como dia inteiro, com aviso 3 dias e 1 dia antes, às 9h. " +
                        "Ligue só em um aparelho. Crie antes uma agenda \"UFES\" no Google Agenda para não misturar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!Agenda.temPermissao(ctx)) {
                    Button(onClick = { pedirAgenda.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Permitir acesso à agenda")
                    }
                } else {
                    if (calendarios.isEmpty()) Text("Nenhuma agenda com permissão de escrita neste aparelho.")
                    calendarios.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            RadioButton(selected = agendaId == c.id, onClick = {
                                val trocou = agendaId != null && agendaId != c.id
                                escopo.launch {
                                    if (trocou) withContext(Dispatchers.IO) { runCatching { Agenda.limpar(ctx) } }
                                    Agenda.escolher(ctx, c.id); agendaId = c.id
                                    val n = runCatching { withContext(Dispatchers.IO) { Agenda.atualizar(ctx, banco) } }
                                    avisos.showSnackbar(n.fold({ "$it evento(s) na agenda ${c.nome}." }, { "Falha na agenda: ${it.message}" }))
                                }
                            })
                            Column { Text(c.nome); Text(c.conta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    if (agendaId != null) {
                        Text("O que vai para a agenda", style = MaterialTheme.typography.titleSmall)
                        Agenda.TipoEvento.entries.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(t in tiposAgenda, { marcado ->
                                    tiposAgenda = if (marcado) tiposAgenda + t else tiposAgenda - t
                                    Agenda.mudarTipos(ctx, tiposAgenda)
                                    escopo.launch { withContext(Dispatchers.IO) { runCatching { Agenda.atualizar(ctx, banco) } } }
                                })
                                Text(t.rotulo)
                            }
                        }
                        TextButton(onClick = {
                            escopo.launch {
                                val n = runCatching { withContext(Dispatchers.IO) { Agenda.atualizar(ctx, banco) } }
                                avisos.showSnackbar(n.fold({ "$it evento(s) atualizados." }, { "Falha na agenda: ${it.message}" }))
                            }
                        }) { Text("Atualizar agenda agora") }
                        TextButton(onClick = {
                            escopo.launch { withContext(Dispatchers.IO) { runCatching { Agenda.limpar(ctx) } }; Agenda.escolher(ctx, null); agendaId = null }
                        }) { Text("Desligar e tirar os eventos do app") }
                    }
                }
            }
            // Gmail é escopo restrito do Google (limite de 100 pessoas sem verificação): fica escondido até liberar no "Sobre".
            if (gmailLiberado) Secao("Notas por e-mail (teste)", "lê o e-mail institucional", icone = Icons.Outlined.MarkEmailUnread, cor = br.ufes.appufes.ui.theme.Etiquetas.roxo) { SecaoNotasEmail(app) }
            Secao("Importação com IA", Ajustes.ia.rotulo, icone = Icons.Outlined.AutoAwesome, cor = br.ufes.appufes.ui.theme.Etiquetas.roxo) {
                Text(
                    "No menu ⋮ da matéria, \"Importar plano com IA\" copia um prompt com o texto do PDF e abre esta IA. " +
                        "Você cola a resposta de volta no app e confere a prévia.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ajustes.Ia.entries.forEach { ia ->
                        ChipApp(selected = Ajustes.ia == ia, onClick = { Ajustes.mudarIa(ctx, ia) }, label = { Text(ia.rotulo) })
                    }
                }
            }
            TituloGrupo("Exportar")
            Secao("Exportar", "boletim em PDF e avaliações em .ics", icone = Icons.Outlined.IosShare, cor = br.ufes.appufes.ui.theme.Etiquetas.laranja) { PainelExportar(banco) }
            TituloGrupo("Curso")
            Secao("Seu curso", br.ufes.appufes.dominio.CatalogoCurso.atual.rotulo, icone = Icons.Outlined.School, cor = br.ufes.appufes.ui.theme.Etiquetas.azul) { br.ufes.appufes.ui.SecaoSeuCurso() }
            Secao("Obrigatórias e optativas", plural(disciplinas.count { it.optativa }, "optativa"), icone = Icons.Outlined.Category, cor = br.ufes.appufes.ui.theme.Etiquetas.azul) {
                Text(
                    "Ao cadastrar, o app marca pela matriz do seu curso. Corrija aqui se precisar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (disciplinas.isEmpty()) Text("Nenhuma matéria cadastrada.")
                disciplinas.forEach { d ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(d.nome, modifier = Modifier.weight(1f))
                        Text(if (d.optativa) "Optativa" else "Obrigatória", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = d.optativa,
                            onCheckedChange = { marcado ->
                                val nova = d.copy(optativa = marcado)
                                disciplinas = disciplinas.map { if (it.id == d.id) nova else it }
                                escopo.launch { banco.disciplinas().atualizar(nova) }
                            },
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            TituloGrupo("Aplicativo")
            // Na versão da Play Store, quem atualiza é a loja.
            if (!br.ufes.appufes.BuildConfig.LOJA) LinhaAtualizacoes { br.ufes.appufes.ui.Atualizacao.procurar(ctx) }
            Secao("Sobre", "versão $versao", icone = Icons.Outlined.Info, cor = br.ufes.appufes.ui.theme.Etiquetas.azul) {
                Text("UFES $versao", style = MaterialTheme.typography.titleSmall, modifier = Modifier.clickable {
                    // Sete toques liberam os testes (notas pelo Gmail), para quem o Augusto convidar.
                    toquesVersao++
                    if (GMAIL_DISPONIVEL && toquesVersao >= 7 && !gmailLiberado) { gmailLiberado = true; ctx.getSharedPreferences("email_notas", Context.MODE_PRIVATE).edit().putBoolean("liberado", true).apply() }
                })
                if (gmailLiberado) Text("Testes liberados: \"Notas por e-mail\" aparece em Integrações.", style = MaterialTheme.typography.bodySmall, color = br.ufes.appufes.ui.theme.Etiquetas.rosa)
                Text("Funciona sem internet. Seus dados ficam neste aparelho e, se você ligar a sincronização ou o backup, numa pasta oculta do app no seu Google Drive.")
                Text(
                    "Regras usadas: média 7 para passar direto (ou a do plano de ensino), nota final = (média + prova final) / 2 com mínimo 5, " +
                        "frequência mínima de 75% e CR = Σ(nota × créditos) / Σ créditos, conforme o Regimento Geral da UFES.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (restaurando) ImportacaoEmAndamento("Restaurando o backup…")
    falhaRestaurar?.let { r -> AvisoImportacao(r) { falhaRestaurar = null } }
    restaurarDrive?.let { (id, data) ->
        AlertDialog(
            onDismissRequest = { restaurarDrive = null },
            title = { Text("Voltar para a cópia de $data?") },
            text = { Text("Os dados atuais são trocados pelos dessa cópia (o atual fica guardado no aparelho) e o app reinicia.") },
            confirmButton = {
                TextButton(onClick = {
                    restaurarDrive = null
                    restaurando = true
                    escopo.launch {
                        val r = runCatching { withContext(Dispatchers.IO) { BackupDrive.restaurar(app, ContaGoogle.tokenSilencioso(ctx) ?: error("Conecte o Drive de novo"), id) } }
                        restaurando = false
                        if (r.isSuccess) {
                            BackupRestaurado.marcar(ctx)
                            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                            exitProcess(0)
                        } else falhaRestaurar = ResultadoImportacao.falha(r.exceptionOrNull()!!, "Não foi possível restaurar.")
                    }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { restaurarDrive = null }) { Text("Cancelar") } },
        )
    }
    restaurarDe?.let { uri ->
        AlertDialog(
            onDismissRequest = { restaurarDe = null },
            title = { Text("Restaurar este backup?") },
            text = { Text("Os dados atuais serão substituídos pelos do arquivo. Uma cópia do estado atual fica guardada no app. O app vai reiniciar.") },
            confirmButton = {
                TextButton(onClick = {
                    restaurarDe = null
                    restaurando = true
                    escopo.launch {
                        val r = runCatching { withContext(Dispatchers.IO) { backup.restaurar(uri) } }
                        restaurando = false
                        if (r.isSuccess) {
                            BackupRestaurado.marcar(ctx)
                            ctx.startActivity(
                                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                            )
                            exitProcess(0) // o banco foi trocado em disco: reabrir do zero evita usar a conexão antiga
                        } else {
                            falhaRestaurar = ResultadoImportacao.falha(r.exceptionOrNull()!!, "Não foi possível restaurar.")
                        }
                    }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { restaurarDe = null }) { Text("Cancelar") } },
        )
    }
}

/** Restaurar reinicia o app; esta marca faz a tela inicial avisar que deu certo quando ele reabre. */
internal object BackupRestaurado {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("backup_restaurado", Context.MODE_PRIVATE)
    @android.annotation.SuppressLint("ApplySharedPref") // o processo acaba logo depois: precisa estar em disco
    fun marcar(ctx: Context) { prefs(ctx).edit().putBoolean("avisar", true).commit() }
    /** Verdadeiro uma vez só, na primeira abertura depois de restaurar. */
    fun foiAgora(ctx: Context) = prefs(ctx).getBoolean("avisar", false).also { if (it) prefs(ctx).edit().remove("avisar").apply() }
}

/** Versões guardadas pela sincronização; voltar a uma troca os dados de todos os aparelhos (ela vira a mais recente). */
@Composable
private fun DialogoVersoes(app: AppUfes, fechar: () -> Unit) {
    val escopo = rememberCoroutineScope()
    val versoes = remember { br.ufes.appufes.data.VersoesSync.listar(app) }
    var escolhida by remember { mutableStateOf<br.ufes.appufes.data.VersoesSync.Versao?>(null) }
    val fmt = remember { java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm") }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Versões anteriores") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("O app guarda uma cópia antes de receber dados do outro aparelho e, no máximo uma vez por hora, antes de enviar. Ficam as 20 mais novas.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (versoes.isEmpty()) Text("Nenhuma versão guardada ainda.")
                versoes.forEach { v ->
                    TextButton(onClick = { escolhida = v }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(v.quando.format(fmt), style = MaterialTheme.typography.bodyLarge)
                            Text(v.motivo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = fechar) { Text("Fechar") } },
    )
    escolhida?.let { v ->
        AlertDialog(
            onDismissRequest = { escolhida = null },
            title = { Text("Voltar para ${v.quando.format(fmt)}?") },
            text = { Text("Os dados de agora são trocados pelos dessa versão (o estado atual também fica guardado). Com a sincronização ligada, o outro aparelho recebe essa versão.") },
            confirmButton = {
                TextButton(onClick = {
                    escolhida = null
                    escopo.launch {
                        val aoVivo = withContext(Dispatchers.IO) {
                            br.ufes.appufes.data.VersoesSync.guardar(app, app.backup, "antes de voltar a uma versão")
                            if (app.backup.aplicarAoVivo(v.arquivo)) true
                            else { app.backup.restaurarArquivo(v.arquivo.copyTo(java.io.File(app.cacheDir, "versao.db"), overwrite = true)); false }
                        }
                        if (aoVivo) fechar() else exitProcess(0)
                    }
                }) { Text("Voltar") }
            },
            dismissButton = { TextButton(onClick = { escolhida = null }) { Text("Cancelar") } },
        )
    }
}

/** Marca escolhida em "Tema e texto", sobre fundo próprio (branco, ou preto para a versão branca) para ler em qualquer tema. */
@Composable
internal fun MarcaUfes(marca: Ajustes.Marca, modifier: Modifier = Modifier, margemBrasao: Int = 2) {
    val recurso = when (marca) {
        Ajustes.Marca.BRASAO -> br.ufes.appufes.R.drawable.marca_brasao_colorido
        Ajustes.Marca.BRASAO_PB -> br.ufes.appufes.R.drawable.marca_brasao_pb
        Ajustes.Marca.LOGO -> br.ufes.appufes.R.drawable.marca_logo_colorido
        Ajustes.Marca.LOGO_PRETO -> br.ufes.appufes.R.drawable.marca_logo_preto
        Ajustes.Marca.LOGO_BRANCO -> br.ufes.appufes.R.drawable.marca_logo_branco
        Ajustes.Marca.NENHUMA -> return
    }
    val brasao = marca == Ajustes.Marca.BRASAO || marca == Ajustes.Marca.BRASAO_PB
    val fundo = if (marca == Ajustes.Marca.LOGO_BRANCO) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(recurso), "Marca da UFES",
        modifier.clip(if (brasao) androidx.compose.foundation.shape.CircleShape else androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(fundo).padding(if (brasao) margemBrasao.dp else 12.dp),
    )
}
