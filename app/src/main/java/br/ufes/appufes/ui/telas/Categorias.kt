package br.ufes.appufes.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Categoria
import br.ufes.appufes.data.CategoriaDao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.DisciplinaDao
import br.ufes.appufes.data.PontoExtraSalvo
import br.ufes.appufes.dominio.CalculoCategoria
import br.ufes.appufes.dominio.DestinoExtra
import kotlinx.coroutines.launch

private val CORES_CATEGORIA = listOf(
    br.ufes.appufes.ui.theme.Etiquetas.azul, br.ufes.appufes.ui.theme.Etiquetas.roxo, br.ufes.appufes.ui.theme.Etiquetas.laranja,
    br.ufes.appufes.ui.theme.Etiquetas.rosa, br.ufes.appufes.ui.theme.Etiquetas.amarelo, br.ufes.appufes.ui.theme.Etiquetas.verde,
)

/** Cor fixa de cada categoria (pela ordem de criação), a mesma no painel e na lista de avaliações. */
fun corCategoria(categorias: List<Categoria>, id: Long?): androidx.compose.ui.graphics.Color? {
    val i = categorias.sortedBy { it.id }.indexOfFirst { it.id == id }
    return if (i < 0) null else CORES_CATEGORIA[i % CORES_CATEGORIA.size]
}

/** Categorias com peso, forma de cálculo e descarte da menor nota; cada uma mostra as avaliações que tem. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PainelCategorias(dao: CategoriaDao, d: Disciplina, categorias: List<Categoria>, avaliacoes: List<Avaliacao> = emptyList()) {
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<Categoria?>(null) }
    val total = categorias.fold(java.math.BigDecimal.ZERO) { a, c -> a + c.peso }
    fun pct(c: Categoria) = if (total.signum() > 0) c.peso.multiply(java.math.BigDecimal(100)).divide(total, 0, java.math.RoundingMode.HALF_UP).toInt() else 0
    CardApp {
        TituloSecao("Categorias") { TextButton(onClick = { editando = Categoria(disciplinaId = d.id, nome = "") }) { Text("Adicionar") } }
        if (categorias.isEmpty()) Text(
            "Opcional: agrupe avaliações (ex.: Provas peso 3, Testes peso 1). Sem categoria, cada avaliação conta com o próprio peso.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        ) else {
            // Uma barra só com a fatia de cada categoria na média.
            Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50))) {
                categorias.sortedBy { it.id }.forEach { c ->
                    val f = pct(c)
                    if (f > 0) Box(Modifier.weight(f.toFloat()).fillMaxHeight().background(corCategoria(categorias, c.id)!!))
                }
            }
        }
        categorias.sortedBy { it.id }.forEach { c ->
            val cor = corCategoria(categorias, c.id)!!
            val delas = avaliacoes.filter { it.categoriaId == c.id }
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(cor.copy(alpha = 0.08f)).clickable { editando = c }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(cor))
                    Column(Modifier.weight(1f)) {
                        Text(c.nome, fontWeight = FontWeight.SemiBold)
                        Text(c.calculo.rotulo + if (c.descartarMenor) " · descarta a menor" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${pct(c)}%", style = MaterialTheme.typography.titleMedium, color = cor)
                        Text("peso ${formatarNota(c.peso)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (delas.isEmpty()) Text("Nenhuma avaliação nesta categoria ainda.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    delas.forEach { a -> Etiqueta(a.nome + (a.nota?.let { " · ${formatarNota(it)}" } ?: ""), cor) }
                }
            }
        }
        val soltas = avaliacoes.filter { it.categoriaId == null }
        if (categorias.isNotEmpty() && soltas.isNotEmpty()) Text(
            "Sem categoria (contam com o próprio peso): " + soltas.joinToString(", ") { it.nome },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    editando?.let { c ->
        DialogoCategoria(c, fechar = { editando = null }, salvar = { nova ->
            escopo.launch { if (nova.id == 0L) dao.inserir(nova) else dao.atualizar(nova) }; editando = null
        }, excluir = if (c.id != 0L) ({ escopo.launch { dao.excluir(c) }; editando = null }) else null)
    }
}

@Composable
private fun DialogoCategoria(inicial: Categoria, fechar: () -> Unit, salvar: (Categoria) -> Unit, excluir: (() -> Unit)?) {
    var nome by remember { mutableStateOf(inicial.nome) }
    var peso by remember { mutableStateOf(formatarNota(inicial.peso)) }
    var calculo by remember { mutableStateOf(inicial.calculo) }
    var descartar by remember { mutableStateOf(inicial.descartarMenor) }
    val pesoLido = lerDecimal(peso).getOrNull()?.takeIf { it.signum() >= 0 }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (inicial.id == 0L) "Nova categoria" else "Editar categoria") },
        text = {
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome (ex.: Provas)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                CampoDecimal("Peso", peso, { peso = it }, pesoLido == null, Modifier.fillMaxWidth())
                Escolha("Como calcular", calculo.rotulo, CalculoCategoria.entries.map { it.rotulo }) { calculo = CalculoCategoria.entries[it] }
                Text(
                    when (calculo) {
                        CalculoCategoria.SOMA -> "Pontos obtidos ÷ pontos possíveis × 10."
                        CalculoCategoria.MEDIA -> "Média das porcentagens de cada avaliação × 10. Só muda algo quando elas valem pontos diferentes."
                        CalculoCategoria.PONDERADA -> "Cada avaliação usa o próprio peso dentro da categoria (ex.: teste 0,3 e prova 0,7)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(descartar, { descartar = it })
                    Text("Descartar a menor nota (quando todas já tiverem nota)")
                }
                if (excluir != null) TextButton(onClick = excluir) { Text("Excluir categoria (as avaliações ficam sem categoria)") }
            }
        },
        confirmButton = {
            TextButton(enabled = nome.isNotBlank() && pesoLido != null, onClick = {
                salvar(inicial.copy(nome = nome.trim(), peso = pesoLido!!, calculo = calculo, descartarMenor = descartar))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}

/** Pontos extras com destino e os limites da conta. */
@Composable
fun PainelExtras(disciplinas: DisciplinaDao, dao: CategoriaDao, d: Disciplina, extras: List<PontoExtraSalvo>, categorias: List<Categoria>, avaliacoes: List<Avaliacao>) {
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<PontoExtraSalvo?>(null) }
    fun alvo(p: PontoExtraSalvo) = when (p.destino) {
        DestinoExtra.MEDIA -> "na média final"
        DestinoExtra.CATEGORIA -> "em " + (categorias.firstOrNull { it.id == p.alvoId }?.nome ?: "?")
        DestinoExtra.AVALIACAO -> "em " + (avaliacoes.firstOrNull { it.id == p.alvoId }?.nome ?: "?")
    }
    // Extras de uma avaliação ficam no card dela; aqui só os da matéria (média e categorias).
    val daMateria = extras.filter { it.destino != DestinoExtra.AVALIACAO }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CardApp {
            TituloSecao("Pontos extras") {
                BotaoNeutro(onClick = { editando = PontoExtraSalvo(disciplinaId = d.id, descricao = "", pontos = java.math.BigDecimal.ONE) }) { Text("Adicionar") }
            }
            if (daMateria.isEmpty()) Text("Nenhum ponto extra na média ou nas categorias. Os de cada avaliação ficam dentro dela.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            daMateria.forEach { p ->
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { editando = p }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.descricao.ifBlank { "Ponto extra" }, fontWeight = FontWeight.SemiBold)
                        Text(alvo(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Etiqueta("+${formatarNota(p.pontos)}", br.ufes.appufes.ui.theme.Etiquetas.verde)
                }
            }
        }
        Secao("Limites da conta", listOf(d.limitarAvaliacao, d.limitarCategoria, d.limitarMedia).count { it }.let { plural(it, "limite ligado", "limites ligados") }) {
            listOf<Triple<String, Boolean, (Boolean) -> Disciplina>>(
                Triple("Nota de cada avaliação não passa do valor dela", d.limitarAvaliacao) { d.copy(limitarAvaliacao = it) },
                Triple("Nota de cada categoria não passa de 10", d.limitarCategoria) { d.copy(limitarCategoria = it) },
                Triple("Média final não passa de 10", d.limitarMedia) { d.copy(limitarMedia = it) },
            ).forEach { (rotulo, marcado, mudar) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(rotulo, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(marcado, { escopo.launch { disciplinas.atualizar(mudar(it)) } })
                }
            }
        }
    }
    editando?.let { p ->
        DialogoExtra(p, categorias, avaliacoes, fechar = { editando = null }, salvar = { novo ->
            escopo.launch { if (novo.id == 0L) dao.inserirExtra(novo) else dao.atualizarExtra(novo) }; editando = null
        }, excluir = if (p.id != 0L) ({ escopo.launch { dao.excluirExtra(p) }; editando = null }) else null)
    }
}

/** Pontos extras de uma avaliação, com os botões para editar a avaliação e somar mais. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtrasDaAvaliacao(dao: CategoriaDao, a: Avaliacao, extras: List<PontoExtraSalvo>, categorias: List<Categoria>, avaliacoes: List<Avaliacao>, editarAvaliacao: () -> Unit) {
    val escopo = rememberCoroutineScope()
    var editando by remember { mutableStateOf<PontoExtraSalvo?>(null) }
    val meus = extras.filter { it.destino == DestinoExtra.AVALIACAO && it.alvoId == a.id }
    meus.forEach { p ->
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { editando = p }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(p.descricao.ifBlank { "Ponto extra" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Etiqueta("+${formatarNota(p.pontos)}", br.ufes.appufes.ui.theme.Etiquetas.verde)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotaoNeutro(onClick = editarAvaliacao) { Text("Editar avaliação") }
        BotaoNeutro(onClick = {
            editando = PontoExtraSalvo(disciplinaId = a.disciplinaId, descricao = "", pontos = java.math.BigDecimal.ONE, destino = DestinoExtra.AVALIACAO, alvoId = a.id)
        }) { Text("+ Ponto extra") }
    }
    editando?.let { p ->
        DialogoExtra(p, categorias, avaliacoes, fechar = { editando = null }, salvar = { novo ->
            escopo.launch { if (novo.id == 0L) dao.inserirExtra(novo) else dao.atualizarExtra(novo) }; editando = null
        }, excluir = if (p.id != 0L) ({ escopo.launch { dao.excluirExtra(p) }; editando = null }) else null)
    }
}

@Composable
private fun DialogoExtra(
    inicial: PontoExtraSalvo, categorias: List<Categoria>, avaliacoes: List<Avaliacao>,
    fechar: () -> Unit, salvar: (PontoExtraSalvo) -> Unit, excluir: (() -> Unit)?,
) {
    var descricao by remember { mutableStateOf(inicial.descricao) }
    var pontos by remember { mutableStateOf(formatarNota(inicial.pontos)) }
    var destino by remember { mutableStateOf(inicial.destino) }
    var alvoId by remember { mutableStateOf(inicial.alvoId) }
    val pontosLidos = lerDecimal(pontos).getOrNull()
    val opcoes: List<Pair<Long, String>> = when (destino) {
        DestinoExtra.MEDIA -> emptyList()
        DestinoExtra.CATEGORIA -> categorias.map { it.id to it.nome }
        DestinoExtra.AVALIACAO -> avaliacoes.map { it.id to it.nome }
    }
    val alvoOk = destino == DestinoExtra.MEDIA || opcoes.any { it.first == alvoId }
    val destinos = DestinoExtra.entries.filter { it != DestinoExtra.CATEGORIA || categorias.isNotEmpty() }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Ponto extra") },
        text = {
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(descricao, { descricao = it }, label = { Text("Descrição (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                CampoDecimal("Pontos", pontos, { pontos = it }, pontosLidos == null, Modifier.fillMaxWidth())
                Escolha("Soma em", destino.rotulo, destinos.map { it.rotulo }) { destino = destinos[it]; alvoId = null }
                if (opcoes.isNotEmpty()) Escolha(destino.rotulo, opcoes.firstOrNull { it.first == alvoId }?.second ?: "Escolha…", opcoes.map { it.second }) { alvoId = opcoes[it].first }
                Text(
                    when (destino) {
                        DestinoExtra.MEDIA -> "Soma direto na média final."
                        DestinoExtra.CATEGORIA -> "Soma na nota (0 a 10) da categoria, depois que ela tiver nota."
                        DestinoExtra.AVALIACAO -> "Soma na nota da avaliação, que depois passa pelo peso."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                if (excluir != null) TextButton(onClick = excluir) { Text("Excluir ponto extra") }
            }
        },
        confirmButton = {
            TextButton(enabled = pontosLidos != null && alvoOk, onClick = {
                salvar(inicial.copy(descricao = descricao.trim(), pontos = pontosLidos!!, destino = destino, alvoId = if (destino == DestinoExtra.MEDIA) null else alvoId))
            }) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}
