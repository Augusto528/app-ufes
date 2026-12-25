package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.OfertaDao
import br.ufes.appufes.data.Professor
import br.ufes.appufes.data.ProfessorDao
import br.ufes.appufes.data.SemestreDao
import br.ufes.appufes.dominio.Busca
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.Professores
import br.ufes.appufes.ui.theme.Etiquetas
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Aba Professores, igual no celular e no PC: contatos salvos, em grupos na ordem escolhida, e os que o app já conhece
 * pelas matérias e pelas turmas escolhidas em Planejar. [escreverNoGmail] e [exportar] (PDF) são de cada aparelho.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaProfessores(
    semestres: SemestreDao, disciplinas: DisciplinaDao, ofertas: OfertaDao, professores: ProfessorDao,
    ordemSalva: String?, guardarOrdem: (String) -> Unit, escreverNoGmail: (String) -> Unit, exportar: (List<LinhaProfessor>) -> Unit,
) {
    val escopo = rememberCoroutineScope()
    val gravados by remember(professores) { professores.todos() }.collectAsState(initial = null)
    val semestre by remember(semestres) { semestres.atual() }.collectAsState(initial = null)
    val todosSemestres by remember(semestres) { semestres.todos() }.collectAsState(initial = emptyList())
    val todas by remember(disciplinas) { disciplinas.observarTodas() }.collectAsState(initial = emptyList())
    val atuais by remember(semestre?.id) { semestre?.let { disciplinas.doSemestre(it.id, false) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val contatos by remember(professores) { professores.contatos() }.collectAsState(initial = emptyList())
    val oferta by remember(ofertas) { ofertas.ultima() }.collectAsState(initial = null)
    var ordem by remember { mutableStateOf(Professores.Ordem.de(ordemSalva)) }
    var busca by rememberSaveable { mutableStateOf("") }
    var fechados by remember { mutableStateOf(emptySet<String>()) }
    var editando by remember { mutableStateOf<Professor?>(null) }

    val salvos = gravados?.filter { !it.ignorado } ?: return PaginaCurso { }
    val cores = coresDasMaterias(atuais.map { it.id })
    val fichas = salvos.map { ficha(it, atuais, todas) }
    val porId = salvos.associateBy { it.id }
    val fichaDe = fichas.associateBy { it.id }
    val vistas = if (busca.isBlank()) fichas else fichas.filter { f ->
        val p = porId.getValue(f.id)
        Busca.combina(busca, p.nome, p.email, p.email2, f.departamentoEfetivo, p.materias, p.observacoes)
    }
    val grupos = Professores.agrupar(vistas, ordem, semestre?.nome)
    val sugestoes = remember(gravados, todas, contatos, oferta, todosSemestres) {
        val emailDe = contatos.associate { it.disciplinaId to it.emailProfessor }
        val nomeSemestre = todosSemestres.associate { it.id to it.nome }
        val dasMaterias = todas.sortedByDescending { nomeSemestre[it.semestreId].orEmpty() }.map { Professores.Citado(it.professor, emailDe[it.id].orEmpty(), it.nome) }
        val daOferta = oferta?.let { o ->
            o.oferta.disciplinas.flatMap { d -> d.turmas.filter { o.turmasEscolhidas[d.codigo] == it.turma }.map { Professores.Citado(it.docente, "", d.nome) } }
        }.orEmpty()
        Professores.sugestoes(dasMaterias + daOferta, gravados.orEmpty().map { it.nome }, gravados.orEmpty().flatMap { listOf(it.email, it.email2) })
    }
    val emailsAtuais = fichas.filter { it.doSemestre }.mapNotNull { porId.getValue(it.id).email.takeIf(Professores::emailValido) }.distinct()
    fun novo(s: Professores.Sugestao) = Professor(nome = s.nome.ifEmpty { Professores.nomeDoEmail(s.email) }, email = s.email, materias = s.materias.joinToString("\n"))
    fun cor(p: Professor): Color = p.listaMaterias.firstNotNullOfOrNull { m -> atuais.firstOrNull { Professores.mesmaMateria(it.nome, m) }?.let { cores[it.id] } }
        ?: Etiquetas.materias[Math.floorMod(CatalogoCurso.chave(p.nome).hashCode(), Etiquetas.materias.size)]

    editando?.let { p ->
        DialogoProfessor(p, atuais, fichaDe[p.id]?.departamentoEfetivo, { editando = null }) { editado, marcadas ->
            editando = null
            escopo.launch { professores.salvar(editado, marcadas) }
        }
    }
    PaginaCurso { largo ->
        item {
            CabecalhoTela("Professores", "Contatos") { BotaoTopo(if (largo) "Professor" else "Novo", principal = true, icone = Icons.Filled.Add) { editando = Professor(nome = "") } }
        }
        if (salvos.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (emailsAtuais.size > 1) BotaoCopiar("Copiar e-mails de ${semestre?.nome}", emailsAtuais.joinToString(", ")) { t, copiar -> BotaoTopo(t, clique = copiar) }
                    BotaoTopo("Exportar PDF") {
                        exportar(Professores.agrupar(fichas, Professores.Ordem.NOME, null).flatMap { it.ids }.map { id ->
                            porId.getValue(id).let { LinhaProfessor(it.nome, fichaDe.getValue(id).departamentoEfetivo.orEmpty(), it.listaMaterias, it.emails, it.observacoes) }
                        })
                    }
                }
            }
            if (salvos.size > 1) item {
                Segmentos(Professores.Ordem.entries.map { it.rotulo }, ordem.ordinal, Modifier.widthIn(max = 520.dp).fillMaxWidth()) { ordem = Professores.Ordem.entries[it]; guardarOrdem(ordem.name) }
            }
            if (salvos.size > 3) item {
                OutlinedTextField(busca, { busca = it }, Modifier.widthIn(max = 520.dp).fillMaxWidth(), label = { Text("Procurar professor") }, placeholder = { Text("Nome, matéria, departamento ou e-mail", maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true)
            }
        }
        if (sugestoes.isNotEmpty()) item(key = "sugestoes") {
            Secao("Encontrados no app", plural(sugestoes.size, "professor", "professores") + " das suas matérias e das turmas escolhidas em Planejar", comecaAberta = salvos.isEmpty()) {
                if (sugestoes.size > 1) TextButton({ escopo.launch { sugestoes.forEach { professores.gravar(novo(it).let { p -> p.copy(nome = p.nome.ifEmpty { p.email }) }) } } }) { Text("Adicionar todos") }
                sugestoes.forEach { s ->
                    LinhaSugestao(
                        s,
                        // Falta o nome ou o e-mail: abre para completar antes de salvar.
                        adicionar = { if (s.nome.isEmpty() || s.email.isEmpty()) editando = novo(s) else escopo.launch { professores.gravar(novo(s)) } },
                        ignorar = { escopo.launch { professores.gravar(Professor(nome = s.nome, email = s.email, ignorado = true)) } },
                    )
                }
            }
        }
        if (salvos.isEmpty()) item {
            EstadoVazio(Icones.Professores, "Guarde aqui o nome, o departamento, as matérias e o e-mail de cada professor, para copiar ou escrever em um toque.") {
                Button({ editando = Professor(nome = "") }) { Text("Adicionar professor") }
            }
        }
        if (salvos.isNotEmpty() && vistas.isEmpty()) item { Text("Ninguém encontrado com essa busca.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        grupos.forEach { g ->
            val chave = "${ordem.name}|${g.titulo}"
            val aberto = chave !in fechados
            g.titulo?.let { t -> item(key = chave) { TituloDoGrupo(t, g.ids.size, aberto) { fechados = if (aberto) fechados + chave else fechados - chave } } }
            if (aberto) g.ids.chunked(if (largo) 2 else 1).forEach { linha ->
                item(key = "$chave|${linha.first()}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        linha.forEach { id ->
                            val p = porId.getValue(id)
                            Box(Modifier.weight(1f)) {
                                CartaoProfessor(p, fichaDe.getValue(id).departamentoEfetivo, cor(p), atuais, escreverNoGmail, { editando = p }) { escopo.launch { professores.excluir(p) } }
                            }
                        }
                        if (largo && linha.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item { Folga() }
    }
}

private fun ficha(p: Professor, atuais: List<Disciplina>, todas: List<Disciplina>) = Professores.Ficha(
    p.id, p.nome, p.departamento, p.listaMaterias,
    codigos = p.listaMaterias.map { m -> todas.firstOrNull { it.codigo.isNotBlank() && Professores.mesmaMateria(it.nome, m) }?.codigo ?: CatalogoCurso.buscar(null, m)?.codigo },
    doSemestre = p.listaMaterias.any { m -> atuais.any { Professores.mesmaMateria(it.nome, m) } },
)

/** Nome do grupo e quantos tem; toque para recolher. */
@Composable
private fun TituloDoGrupo(titulo: String, quantos: Int, aberto: Boolean, alternar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = alternar).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(titulo, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
        Text("$quantos", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Icon(if (aberto) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (aberto) "Recolher" else "Abrir", Modifier.size(20.dp), tint = c.onSurfaceVariant)
    }
}

/** Copia [conteudo] e mostra "Copiado" por um instante no lugar de [texto]. */
@Suppress("DEPRECATION") // o LocalClipboard novo não tem uma forma comum ao celular e ao PC de guardar texto
@Composable
private fun BotaoCopiar(texto: String, conteudo: String, botao: @Composable (texto: String, copiar: () -> Unit) -> Unit) {
    val area = LocalClipboardManager.current
    var copiado by remember { mutableStateOf(false) }
    LaunchedEffect(copiado) { if (copiado) { delay(1800); copiado = false } }
    botao(if (copiado) "Copiado" else texto) { area.setText(AnnotatedString(conteudo)); copiado = true }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartaoProfessor(p: Professor, departamento: String?, cor: Color, atuais: List<Disciplina>, escreverNoGmail: (String) -> Unit, editar: () -> Unit, apagar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var confirmar by remember(p.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(c.surfaceContainer)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(cor))
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(cor.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    Text(Professores.iniciais(p.nome), style = MaterialTheme.typography.titleMedium, color = cor)
                }
                Column {
                    Text(p.nome, style = MaterialTheme.typography.titleMedium)
                    departamento?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
                }
            }
            if (p.listaMaterias.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.listaMaterias.forEach { m -> Etiqueta(m, if (atuais.any { Professores.mesmaMateria(it.nome, m) }) cor else c.onSurfaceVariant) }
            }
            p.emails.forEach { CaixaEmail(it, escreverNoGmail) }
            if (p.emails.isEmpty()) Text("Sem e-mail ainda. Toque em Editar para adicionar.", style = MaterialTheme.typography.bodySmall, color = Etiquetas.amarelo)
            if (p.observacoes.isNotBlank()) Text(p.observacoes, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(editar) { Text("Editar") }
                TextButton({ if (confirmar) apagar() else confirmar = true }) { Text(if (confirmar) "Confirmar: apagar" else "Apagar", color = if (confirmar) c.error else c.primary) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaixaEmail(email: String, escreverNoGmail: (String) -> Unit) {
    val abrir = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SelectionContainer { Text(email, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BotaoCopiar("Copiar", email) { t, copiar -> BotaoEmail(t, copiar) }
            BotaoEmail("Gmail") { escreverNoGmail(email) }
            BotaoEmail("Outro app") { runCatching { abrir.openUri("mailto:$email") } }
        }
    }
}

/** Como o BotaoNeutro, mais estreito: os três cabem numa linha no celular. */
@Composable
private fun BotaoEmail(texto: String, clique: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Button(clique, contentPadding = PaddingValues(horizontal = 14.dp), colors = ButtonDefaults.buttonColors(containerColor = c.surfaceContainerHighest, contentColor = c.onSurface)) { Text(texto) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinhaSugestao(s: Professores.Sugestao, adicionar: () -> Unit, ignorar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surfaceContainerHigh).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(max = 420.dp).padding(end = 8.dp)) {
            Text(s.rotulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            val detalhe = listOf(s.email.takeIf { it != s.rotulo }.orEmpty(), s.materias.joinToString(", ")).filter { it.isNotEmpty() }.joinToString(" · ")
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.email.isNotEmpty()) BotaoCopiar("Copiar e-mail", s.email) { t, copiar -> TextButton(copiar) { Text(t) } }
            TextButton(ignorar) { Text("Ignorar") }
            TextButton(adicionar) { Text("Adicionar", fontWeight = FontWeight.Bold) }
        }
    }
}

/** [salvar] recebe o professor e as matérias deste semestre marcadas. [deduzido]: departamento pelas matérias, se o campo ficar vazio. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoProfessor(p: Professor, atuais: List<Disciplina>, deduzido: String?, fechar: () -> Unit, salvar: (Professor, List<Long>) -> Unit) {
    fun tem(d: Disciplina, l: List<String>) = l.any { Professores.mesmaMateria(it, d.nome) }
    var nome by remember { mutableStateOf(p.nome) }
    var email by remember { mutableStateOf(p.email) }
    var email2 by remember { mutableStateOf(p.email2) }
    var departamento by remember { mutableStateOf(p.departamento) }
    var marcadas by remember { mutableStateOf(atuais.filter { tem(it, p.listaMaterias) }.map { it.id }.toSet()) }
    var outras by remember { mutableStateOf(p.listaMaterias.filter { m -> atuais.none { Professores.mesmaMateria(it.nome, m) } }.joinToString("\n")) }
    var observacoes by remember { mutableStateOf(p.observacoes) }
    fun emailOk(e: String) = e.isBlank() || Professores.emailValido(e)
    val largura = Modifier.fillMaxWidth()
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (p.id == 0L) "Novo professor" else "Editar professor") },
        text = {
            Column(Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, largura, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(email, { email = it }, largura, label = { Text("E-mail") }, isError = !emailOk(email), singleLine = true)
                OutlinedTextField(email2, { email2 = it }, largura, label = { Text("Outro e-mail (opcional)") }, isError = !emailOk(email2), singleLine = true)
                Box {
                    var lista by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        departamento, { departamento = it }, largura, label = { Text("Departamento") }, singleLine = true,
                        trailingIcon = { IconButton({ lista = true }) { Icon(Icons.Filled.ExpandMore, "Escolher departamento") } },
                        supportingText = { Text(if (deduzido != null && p.departamento.isBlank()) "Vazio: $deduzido, pelo código das matérias." else "Vazio: o app usa o código das matérias.") },
                    )
                    DropdownMenu(lista, { lista = false }) {
                        Professores.departamentos.forEach { d -> DropdownMenuItem({ Text(d) }, { departamento = d; lista = false }) }
                    }
                }
                if (atuais.isNotEmpty()) {
                    Text("Matérias deste semestre", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val c = MaterialTheme.colorScheme
                        atuais.forEach { d ->
                            val marcada = d.id in marcadas
                            // Um tom acima do ChipApp, que sumiria no fundo da janela.
                            Text(
                                d.nome, Modifier.clip(CircleShape).background(if (marcada) c.primary else c.surfaceContainerHighest)
                                    .toggleable(marcada, role = Role.Checkbox) { marcadas = if (it) marcadas + d.id else marcadas - d.id }.padding(horizontal = 14.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelLarge, color = if (marcada) c.onPrimary else c.onSurface,
                            )
                        }
                    }
                }
                OutlinedTextField(outras, { outras = it }, largura, label = { Text(if (atuais.isEmpty()) "Matérias (uma por linha)" else "Outras matérias (uma por linha)") })
                OutlinedTextField(observacoes, { observacoes = it }, largura, label = { Text("Observações (sala, atendimento, telefone…)") })
            }
        },
        confirmButton = {
            TextButton(enabled = nome.isNotBlank() && emailOk(email) && emailOk(email2), onClick = {
                val escolhidas = atuais.filter { it.id in marcadas }
                val materias = (escolhidas.map { it.nome } + outras.lines().map { it.trim() }.filter { it.isNotEmpty() }).distinctBy(CatalogoCurso::chave)
                salvar(
                    p.copy(nome = nome.trim(), email = email.trim(), email2 = email2.trim(), departamento = departamento.trim(), materias = materias.joinToString("\n"), observacoes = observacoes.trim()),
                    escolhidas.map { it.id },
                )
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(fechar) { Text("Cancelar") } },
    )
}
