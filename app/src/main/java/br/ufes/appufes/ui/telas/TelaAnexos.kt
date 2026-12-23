package br.ufes.appufes.ui.telas

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Anotacao
import br.ufes.appufes.data.ArquivoAnexo
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.dominio.AulaDoAnexo
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.TemasDasAulas
import br.ufes.appufes.ui.Anexos
import br.ufes.appufes.ui.theme.Etiquetas
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val DIA_AULA: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd/MM", PT_BR)

/** Todos os anexos (gerais e de cada matéria), com filtro por matéria. Cada anexo pode apontar para uma aula. */
@Composable
fun TelaAnexos(banco: BancoApp, voltar: () -> Unit) {
    val anexos by banco.extras().todasAnotacoes().collectAsState(initial = emptyList())
    val arquivos by banco.extras().arquivos().collectAsState(initial = emptyList())
    val materias by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val semestre by banco.semestres().atual().collectAsState(initial = null)
    var filtro by rememberSaveable { mutableStateOf<Long?>(-1L) } // -1 = todos, 0 = gerais, id = matéria
    var editando by remember { mutableStateOf<Anotacao?>(null) }
    val nomes = materias.associate { it.id to it.nome }
    // Chips: matérias do semestre atual e qualquer outra que já tenha anexo.
    val comAnexo = anexos.mapNotNull { it.disciplinaId }.toSet()
    val chips = materias.filter { (it.semestreId == semestre?.id && !it.arquivada) || it.id in comAnexo }.sortedBy { it.nome }
    val visiveis = anexos.filter { a ->
        when (filtro) { -1L -> true; 0L -> a.disciplinaId == null; else -> a.disciplinaId == filtro }
    }
    TelaComVoltar("Anexos", voltar, flutuante = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
            BotaoFlutuante(Icons.Outlined.Add, "Anexo") { editando = Anotacao(disciplinaId = filtro?.takeIf { it > 0 }, texto = "") }
        }
    }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 1040.dp).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipApp(filtro == -1L, { filtro = -1L }, { Text("Todos") })
                    ChipApp(filtro == 0L, { filtro = 0L }, { Text("Gerais") })
                    chips.forEach { d -> ChipApp(filtro == d.id, { filtro = d.id }, { Text(abreviarNome(d.nome)) }) }
                }
            }
            if (visiveis.isEmpty()) item {
                CardApp {
                    EstadoVazio(Icons.Outlined.AttachFile, "Guarde aqui fotos do quadro, o PDF das anotações do tablet, listas e gabaritos. Ligue cada um a uma matéria e à aula do dia.")
                }
            }
            items(visiveis, key = { it.id }) { a ->
                CardAnexo(a, arquivos.filter { it.anotacaoId == a.id }, a.disciplinaId?.let(nomes::get)) { editando = a }
            }
        }
    }
    editando?.let { EditorAnexo(banco, it, arquivos.filter { f -> f.anotacaoId == it.id }) { editando = null } }
}

/**
 * Anexos de uma matéria, para a aba da matéria: um calendário com o conteúdo de cada aula (tópicos do plano de ensino,
 * distribuídos pelas horas) e os anexos de cada dia. Sem plano ou sem aulas, vira uma lista simples.
 */
@Composable
fun AnexosDaMateria(banco: BancoApp, disciplinaId: Long) {
    val lista by remember(disciplinaId) { banco.extras().anotacoes(disciplinaId) }.collectAsState(initial = emptyList())
    val arquivos by banco.extras().arquivos().collectAsState(initial = emptyList())
    val plano by remember(disciplinaId) { banco.planos().observar(disciplinaId) }.collectAsState(initial = null)
    val aulas by remember(disciplinaId) { banco.frequencia().aulas(disciplinaId) }.collectAsState(initial = emptyList())
    var editando by remember { mutableStateOf<Anotacao?>(null) }
    val hoje = LocalDate.now()
    val topicos = plano?.listaTopicos.orEmpty()
    val validas = aulas.filter { it.estado != EstadoAula.CANCELADA && it.estado != EstadoAula.NAO_ACONTECEU }
    val temas = remember(topicos, validas) { TemasDasAulas.distribuir(topicos.map { it.second }, validas.map { it.data to it.unidades }) }
    val diasDoTopico = topicos.indices.map { i -> temas.filterValues { i in it }.keys.sorted() }
    fun novoNoDia(dia: LocalDate?) { editando = Anotacao(disciplinaId = disciplinaId, texto = "", dataAula = dia) }
    // Abre de início o tópico da aula de hoje (ou da última que passou).
    val atual = temas.keys.filter { it <= hoje }.maxOrNull()?.let { temas[it]?.lastOrNull() } ?: 0
    var abertos by rememberSaveable(disciplinaId) { mutableStateOf(setOf(atual)) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CardApp {
            TituloSecao("Anexos") { BotaoNeutro({ novoNoDia(null) }) { Text("+ Novo") } }
            Text(
                when {
                    temas.isNotEmpty() -> "Tema de cada aula estimado pelas horas de cada tópico do plano de ensino."
                    topicos.isEmpty() -> (if (lista.isEmpty()) "Guarde a foto do quadro e suas anotações de cada aula. " else "") + "Com o plano de ensino importado, os anexos ficam separados pelo tema de cada aula."
                    else -> "Guarde a foto do quadro e suas anotações de cada aula."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (temas.isEmpty()) {
            lista.sortedByDescending { it.dataAula ?: it.criadaEm }.forEach { a -> CardAnexo(a, arquivos.filter { it.anotacaoId == a.id }, null) { editando = a } }
        } else {
            topicos.forEachIndexed { i, (nome, horas) ->
                val dias = diasDoTopico[i]
                val anexosDoTema = lista.filter { it.dataAula in dias }
                val aberto = i in abertos
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.fillMaxWidth().clickable { abertos = if (aberto) abertos - i else abertos + i }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(nome, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = if (dias.isNotEmpty() && dias.last() < hoje) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            Text(listOfNotNull(horas?.let { "$it h" }, if (dias.isEmpty()) null else "${dias.size} aula${if (dias.size == 1) "" else "s"}",
                                dias.firstOrNull()?.let { a -> if (a == dias.last()) a.format(DIA_AULA) else "${a.format(DIA_AULA)} a ${dias.last().format(DIA_AULA)}" },
                                if (anexosDoTema.isEmpty()) null else "${anexosDoTema.size} anexo${if (anexosDoTema.size == 1) "" else "s"}").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { novoNoDia(dias.filter { it <= hoje }.maxOrNull() ?: dias.firstOrNull()) }) { Icon(Icons.Outlined.Add, "Anexar em $nome") }
                    }
                    if (aberto) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dias.forEach { dia ->
                            val doDia = lista.filter { it.dataAula == dia }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(dia.format(DIA_AULA), Modifier.width(84.dp), style = MaterialTheme.typography.labelLarge,
                                    color = if (dia == hoje) MaterialTheme.colorScheme.primary else if (dia < hoje) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(when { dia == hoje -> "hoje"; dia < hoje -> "dada"; else -> "prevista" } +
                                    (temas[dia].orEmpty().filter { it != i }.takeIf { it.isNotEmpty() }?.let { o -> " · também tópico ${o.joinToString { (it + 1).toString() }}" } ?: ""),
                                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { novoNoDia(dia) }) { Text("Anexar") }
                            }
                            doDia.forEach { a -> CardAnexo(a, arquivos.filter { it.anotacaoId == a.id }, null) { editando = a } }
                        }
                    }
                }
            }
            val soltos = lista.filter { a -> a.dataAula == null || a.dataAula !in temas }
            if (soltos.isNotEmpty()) {
                Text("Outros anexos da matéria", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                soltos.sortedByDescending { it.dataAula ?: it.criadaEm }.forEach { a -> CardAnexo(a, arquivos.filter { it.anotacaoId == a.id }, null) { editando = a } }
            }
        }
    }
    editando?.let { EditorAnexo(banco, it, arquivos.filter { f -> f.anotacaoId == it.id }) { editando = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardAnexo(a: Anotacao, arquivos: List<ArquivoAnexo>, materia: String?, editar: () -> Unit) {
    val ctx = LocalContext.current
    CardApp(Modifier.clickable(onClick = editar)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(a.titulo.ifBlank { a.texto.lineSequence().firstOrNull()?.take(60).orEmpty() }.ifBlank { "Anexo" },
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((a.dataAula ?: a.criadaEm).format(DIA_AULA), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (materia != null) Etiqueta(materia, MaterialTheme.colorScheme.primary)
            if (a.dataAula != null) Etiqueta("Aula de ${a.dataAula.format(DIA_AULA)}", Etiquetas.azul)
            else if (a.disciplinaId == null) Etiqueta("Geral", Etiquetas.roxo)
        }
        if (a.texto.isNotBlank() && a.titulo.isNotBlank()) Text(a.texto, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        if (arquivos.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            arquivos.forEach { f ->
                AssistChip(
                    onClick = { Anexos.abrir(ctx, f.arquivo) },
                    label = { Text(f.nome.ifBlank { if (Anexos.ehImagem(f.arquivo)) "Foto" else "Arquivo" }, maxLines = 1) },
                    leadingIcon = { Icon(if (Anexos.ehImagem(f.arquivo)) Icons.Outlined.Image else Icons.Outlined.PictureAsPdf, null) },
                )
            }
        }
    }
}

/**
 * Criar ou editar um anexo: título, texto, matéria (ou geral), aula e vários arquivos com rótulo.
 * Arquivo novo é copiado na hora para o app; se cancelar, a cópia é apagada.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorAnexo(banco: BancoApp, inicial: Anotacao, arquivosIniciais: List<ArquivoAnexo>, fechar: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val hoje = LocalDate.now()
    var titulo by remember { mutableStateOf(inicial.titulo) }
    var texto by remember { mutableStateOf(inicial.texto) }
    var materiaId by remember { mutableStateOf(inicial.disciplinaId) }
    var dataAula by remember { mutableStateOf(inicial.dataAula) }
    var tocouAula by remember { mutableStateOf(inicial.id != 0L || inicial.dataAula != null) }
    val arquivos = remember { mutableStateListOf<ArquivoAnexo>().apply { addAll(arquivosIniciais) } }
    val novos = remember { mutableSetOf<String>() }
    var confirmarExclusao by remember { mutableStateOf(false) }

    val semestre by banco.semestres().atual().collectAsState(initial = null)
    val todas by banco.disciplinas().observarTodas().collectAsState(initial = emptyList())
    val materias: List<Disciplina> = todas.filter { (it.semestreId == semestre?.id && !it.arquivada) || it.id == materiaId }.sortedBy { it.nome }
    val aulas by remember(materiaId) { materiaId?.let { banco.frequencia().aulas(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val datas = aulas.map { it.data }
    // Anexo novo: já aponta para a aula de hoje (ou a última), até você escolher outra.
    LaunchedEffect(materiaId, datas) { if (!tocouAula) dataAula = AulaDoAnexo.sugerida(hoje, datas) }

    var fotoPendente by remember { mutableStateOf<String?>(null) }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { Anexos.copiar(ctx, uri) }.onSuccess { nome ->
                novos += nome
                arquivos += ArquivoAnexo(anotacaoId = inicial.id, arquivo = nome, nome = Anexos.nomeOriginal(ctx, uri))
            }
        }
    }
    val fotografar = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val nome = fotoPendente
        if (ok && nome != null) {
            novos += nome
            arquivos += ArquivoAnexo(anotacaoId = inicial.id, arquivo = nome, nome = if (arquivos.none { it.nome == "Quadro" }) "Quadro" else "Quadro ${arquivos.count { it.nome.startsWith("Quadro") } + 1}")
        } else if (nome != null) Anexos.apagar(ctx, nome)
        fotoPendente = null
    }
    fun cancelar() { novos.forEach { Anexos.apagar(ctx, it) }; fechar() }

    AlertDialog(
        onDismissRequest = ::cancelar,
        title = { Text(if (inicial.id == 0L) "Novo anexo" else "Anexo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(titulo, { titulo = it }, Modifier.fillMaxWidth(), label = { Text("Título (opcional)") }, singleLine = true)
                OutlinedTextField(texto, { texto = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 8, label = { Text("Anotação") })
                Text("Matéria", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipApp(materiaId == null, { materiaId = null; dataAula = null; tocouAula = true }, { Text("Geral") })
                    materias.forEach { d -> ChipApp(materiaId == d.id, { materiaId = d.id; if (inicial.id != 0L) tocouAula = false }, { Text(abreviarNome(d.nome)) }) }
                }
                if (materiaId != null) {
                    Text("Aula", style = MaterialTheme.typography.labelLarge)
                    val opcoes = AulaDoAnexo.opcoes(hoje, datas, dataAula)
                    if (opcoes.isEmpty()) Text("Sem aulas registradas nesta matéria.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChipApp(dataAula == null, { dataAula = null; tocouAula = true }, { Text("Nenhuma") })
                        opcoes.forEach { d ->
                            ChipApp(dataAula == d, { dataAula = d; tocouAula = true }, { Text(if (d == hoje) "Hoje" else d.format(DIA_AULA)) })
                        }
                    }
                }
                Text("Arquivos", style = MaterialTheme.typography.labelLarge)
                arquivos.forEachIndexed { i, f ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton({ Anexos.abrir(ctx, f.arquivo) }) {
                            Icon(if (Anexos.ehImagem(f.arquivo)) Icons.Outlined.Image else Icons.Outlined.PictureAsPdf, "Abrir")
                        }
                        OutlinedTextField(f.nome, { arquivos[i] = f.copy(nome = it) }, Modifier.weight(1f), singleLine = true,
                            placeholder = { Text("Rótulo, ex.: Quadro, Minhas anotações") })
                        IconButton({ arquivos.removeAt(i) }) { Icon(Icons.Outlined.Close, "Tirar arquivo") }
                    }
                }
                Row {
                    TextButton(onClick = { val (n, u) = Anexos.novaFoto(ctx); fotoPendente = n; fotografar.launch(u) }) {
                        Icon(Icons.Outlined.PhotoCamera, null); Text(" Foto")
                    }
                    TextButton(onClick = { escolher.launch(arrayOf("application/pdf", "image/*", "*/*")) }) {
                        Icon(Icons.Outlined.AttachFile, null); Text(" Arquivos")
                    }
                }
                if (inicial.id != 0L) TextButton(onClick = { confirmarExclusao = true }) { Text("Excluir anexo", color = Etiquetas.vermelho) }
            }
        },
        confirmButton = {
            TextButton(enabled = texto.isNotBlank() || titulo.isNotBlank() || arquivos.isNotEmpty(), onClick = {
                val salvo = inicial.copy(titulo = titulo.trim(), texto = texto.trim(), disciplinaId = materiaId, dataAula = dataAula.takeIf { materiaId != null })
                val lista = arquivos.toList()
                val removidos = arquivosIniciais.map { it.arquivo } - lista.map { it.arquivo }.toSet()
                escopo.launch {
                    banco.extras().salvarAnexo(salvo, lista.map { it.copy(nome = it.nome.trim()) })
                    removidos.forEach { Anexos.apagar(ctx, it) }
                }
                fechar()
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = ::cancelar) { Text("Cancelar") } },
    )
    if (confirmarExclusao) AlertDialog(
        onDismissRequest = { confirmarExclusao = false },
        title = { Text("Excluir este anexo?") },
        text = { Text("A anotação e os arquivos dela saem deste aparelho e, com a sincronização ligada, dos outros.") },
        confirmButton = {
            TextButton(onClick = {
                val nomes = (arquivosIniciais.map { it.arquivo } + novos).distinct()
                escopo.launch { banco.extras().excluirAnotacao(inicial); nomes.forEach { Anexos.apagar(ctx, it) } }
                confirmarExclusao = false; fechar()
            }) { Text("Excluir") }
        },
        dismissButton = { TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar") } },
    )
}
