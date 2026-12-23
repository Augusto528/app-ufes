package br.ufes.appufes.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import br.ufes.appufes.ui.telas.BotaoNeutro
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.ufes.appufes.data.CursoJson
import br.ufes.appufes.data.Cursos
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.Etiqueta
import br.ufes.appufes.ui.telas.IconeRedondo
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Correções dos dados do curso: viram issues no repositório público do site, conferidas pelo revisor do curso. */
object Feedback {
    private const val REPO = "https://github.com/augusto528/augusto528.github.io"

    private fun versao(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"

    /** [item]: o que está errado (ex.: "Cálculo II (MAT15931)"). Abre o formulário já preenchido com o curso e o PPC. */
    fun correcao(ctx: Context, item: String): String {
        val c = CatalogoCurso.atual
        return "$REPO/issues/new?" + listOf(
            "template" to "correcao-curso.yml", "title" to "[${c.curso} ${c.ppc}] $item",
            "curso" to "${c.curso} (${c.campus}) · PPC ${c.ppc} · ${c.id}", "item" to item, "versao" to versao(ctx),
        ).joinToString("&") { (k, v) -> "$k=${Uri.encode(v)}" }
    }

    fun pedirCurso(ctx: Context) = "$REPO/issues/new?template=pedido-curso.yml&versao=${Uri.encode(versao(ctx))}"
}

/** Botão discreto "Algo errado aqui?" para quem cursa o curso apontar erro na matriz. */
@Composable
fun AlgoErrado(item: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    TextButton(onClick = { runCatching { uri.openUri(Feedback.correcao(ctx, item)) } }, modifier = modifier) {
        Text("Algo errado aqui?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Selo do curso: quem revisa e quando alunos conferiram os dados. */
@Composable
fun SeloCurso() {
    val c = CatalogoCurso.atual
    c.conferidoEm?.let { Etiqueta("Conferido por alunos em ${formatarData(it)}", Etiquetas.verde) }
        ?: Etiqueta("Ainda não conferido por alunos", Etiquetas.amarelo)
    c.revisor?.let { Text("Revisor do curso: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

private fun formatarData(iso: String) = runCatching { LocalDate.parse(iso).let { "%02d/%02d/%d".format(it.dayOfMonth, it.monthValue, it.year) } }.getOrDefault(iso)

/**
 * Escolha do curso e do ano de entrada. Baixa do site só o arquivo do PPC daquele curso.
 * [cancelar] nulo = primeira abertura (sem cancelar; dá para seguir com a Engenharia Elétrica que vem no app).
 */
@Composable
fun EscolherCurso(cancelar: (() -> Unit)?, pronto: () -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val escopo = rememberCoroutineScope()
    var cursos by remember { mutableStateOf<List<CursoJson.Curso>?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var baixando by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }
    var busca by remember { mutableStateOf("") }
    var ano by remember { mutableStateOf((Cursos.anoEntrada(ctx) ?: LocalDate.now().year).toString()) }
    LaunchedEffect(tentativa) {
        erro = null
        runCatching { withContext(Dispatchers.IO) { Cursos.indice() } }
            .onSuccess { cursos = it }
            .onFailure { erro = "Sem conexão com o site dos cursos (${it.message}). Tente de novo ou siga com a Engenharia Elétrica, que já vem no app." }
    }
    val anoNum = ano.toIntOrNull()?.takeIf { it in 1950..2100 }

    Dialog(onDismissRequest = { cancelar?.invoke() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnBackPress = cancelar != null, dismissOnClickOutside = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).safeDrawingPadding()) {
            LazyColumn(
                Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconeRedondo(Icons.Outlined.School, MaterialTheme.colorScheme.primary, 72)
                        Text("Qual é o seu curso?", style = MaterialTheme.typography.headlineMedium)
                        Text("O app baixa só a matriz do seu curso (obrigatórias, optativas, pré-requisitos e horas do PPC). Depois funciona sem internet.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    OutlinedTextField(ano, { ano = it.filter(Char::isDigit).take(4) }, label = { Text("Ano de entrada no curso") }, singleLine = true,
                        isError = anoNum == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text("Define o PPC (versão do currículo) que vale para você.") })
                }
                if ((cursos?.size ?: 0) > 5) item {
                    OutlinedTextField(busca, { busca = it }, label = { Text("Buscar curso pelo nome") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Outlined.Search, null) })
                }
                erro?.let { e ->
                    item {
                        Text(e, color = Etiquetas.amarelo)
                        TextButton(onClick = { tentativa++ }) { Text("Tentar de novo") }
                    }
                }
                if (cursos == null && erro == null) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                items(cursos.orEmpty().filter { busca.isBlank() || br.ufes.appufes.dominio.Busca.combina(busca, it.nome, it.campus) }, key = { it.id }) { c ->
                    val ppc = anoNum?.let { CursoJson.ppcDoAno(c, it) }
                    CardApp(Modifier.clickable(enabled = ppc != null && baixando == null) {
                        baixando = c.id
                        escopo.launch {
                            runCatching { withContext(Dispatchers.IO) { Cursos.escolher(ctx, ppc!!, anoNum!!) } }
                                .onSuccess { baixando = null; pronto() }
                                .onFailure { baixando = null; erro = "Não deu para baixar o curso: ${it.message}" }
                        }
                    }) {
                        Text(c.nome, style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(c.campus.ifBlank { null }, ppc?.let { "PPC ${it.ppc}" }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (baixando == c.id) Text("Baixando…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { runCatching { uri.openUri(Feedback.pedirCurso(ctx)) } }) { Text("Meu curso não está aqui") }
                        if (cursos == null) {
                            BotaoNeutro(onClick = { Cursos.marcarPadrao(ctx); pronto() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Seguir com Engenharia Elétrica (vem no app)")
                            }
                        }
                        cancelar?.let { TextButton(onClick = it) { Text("Cancelar") } }
                    }
                }
            }
        } }
    }
}

/** Seção "Seu curso" dos Ajustes: trocar de curso e buscar correções aprovadas. */
@Composable
fun SecaoSeuCurso() {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var trocar by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val c = CatalogoCurso.atual
    Text("${c.curso} · ${c.campus} · PPC ${c.ppc}", style = MaterialTheme.typography.titleSmall)
    Cursos.anoEntrada(ctx)?.let { Text("Entrada em $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    SeloCurso()
    Text("Os dados do curso vêm de um arquivo público, conferido por alunos. Viu um erro? Use \"Algo errado aqui?\" nas listas de matérias.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(onClick = {
        aviso = "Procurando…"
        escopo.launch {
            aviso = runCatching { withContext(Dispatchers.IO) { Cursos.atualizar(ctx) } }.fold(
                { mudou -> if (mudou) { ctx.achaActivity()?.recreate(); "Curso atualizado." } else "Já está na versão mais nova." },
                { "Não deu para buscar: ${it.message}" },
            )
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Buscar correções do curso") }
    BotaoNeutro(onClick = { trocar = true }, modifier = Modifier.fillMaxWidth()) { Text("Trocar de curso ou ano de entrada") }
    AlgoErrado("Dados gerais do curso (horas, PPC, ênfases)")
    aviso?.let { Text(it) }
    if (trocar) EscolherCurso(cancelar = { trocar = false }) { trocar = false; ctx.achaActivity()?.recreate() }
}
