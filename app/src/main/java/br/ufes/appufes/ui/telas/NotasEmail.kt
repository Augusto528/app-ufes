package br.ufes.appufes.ui.telas

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.GmailApi
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.LeitorEmailNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.TipoAvaliacao
import br.ufes.appufes.ui.Ajustes
import br.ufes.appufes.ui.ContaGoogle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

/** Linha editável da prévia: você confere matéria, avaliação e nota antes de gravar. */
private class Linha(val s: LeitorEmailNotas.Sugestao, val materia: LeitorEmailNotas.Materia) {
    /** Sem avaliação parecida e com título do Sala de Aula: cria uma avaliação nova com esse nome. */
    var criar by mutableStateOf(s.avaliacaoId == null && s.titulo != null)
    var avaliacaoId by mutableStateOf(s.avaliacaoId)
    var nota by mutableStateOf(s.nota?.let(::formatarNota) ?: "")
    var marcada by mutableStateOf(s.identificado && s.nota != null && (s.avaliacaoId != null || s.titulo != null))
    var aberta by mutableStateOf(false)
    val pronta get() = (criar || avaliacaoId != null) && lerDecimal(nota).getOrNull() != null
}

/**
 * Interruptor único da função "Notas por e-mail" (Gmail). Desligado (decisão de 18/12/2026, até haver aval da UFES):
 * some da UI, inclusive o easter egg de 7 toques e a opção de quem já tinha e-mail salvo (prefs email_notas),
 * e o escopo gmail.readonly nunca é pedido. Para reativar, troque para true.
 */
const val GMAIL_DISPONIVEL = false

/** Seção dos Ajustes: buscar notas no e-mail institucional (teste). */
@Composable
fun SecaoNotasEmail(app: AppUfes) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("email_notas", Context.MODE_PRIVATE) }
    var email by remember { mutableStateOf(prefs.getString("email", "") ?: "") }
    var matricula by remember { mutableStateOf(prefs.getString("matricula", "") ?: "") }
    var nome by remember { mutableStateOf(prefs.getString("nome", "") ?: "") }
    var estado by remember { mutableStateOf<String?>(null) }
    val linhas = remember { mutableStateListOf<Linha>() }
    var previa by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()

    fun buscar(token: String) = escopo.launch {
        estado = "Lendo e-mails…"
        val r = runCatching {
            val banco = app.banco
            val s = banco.semestres().atual().first() ?: error("Defina o semestre atual em Matérias.")
            val materias = banco.disciplinas().listaDoSemestre(s.id).filter { it.situacao == SituacaoDisciplina.CURSANDO }.map { d ->
                LeitorEmailNotas.Materia(d.id, d.nome, d.codigo, banco.avaliacoes().listaDaDisciplina(d.id).filter { it.nota == null }.map { LeitorEmailNotas.Pendente(it.id, it.nome, it.notaMaxima) })
            }
            val emails = withContext(Dispatchers.IO) { GmailApi(token).buscar() }
            // E-mails vêm do mais novo ao mais antigo: fica a nota mais recente de cada trabalho.
            emails.mapNotNull { e -> LeitorEmailNotas.analisar(e, materias, matricula, nome)?.let { sug -> Linha(sug, materias.first { it.id == sug.materiaId }) } }
                .distinctBy { Triple(it.s.materiaId, it.s.titulo ?: it.s.avaliacaoId, if (it.s.titulo == null && it.s.avaliacaoId == null) it.s.email.id else "") }
        }
        r.onSuccess { l -> linhas.clear(); linhas.addAll(l); estado = if (l.isEmpty()) "Nenhuma nota nova encontrada nos e-mails dos últimos 120 dias." else null; previa = l.isNotEmpty() }
            .onFailure { estado = it.message ?: "Falhou." }
    }
    val conectar = ContaGoogle.conectar({ ContaGoogle.pedidoGmail(email.trim()) }) { r ->
        r.onSuccess { buscar(it) }.onFailure {
            estado = "Não deu para conectar: ${it.message}. Se for o e-mail da UFES, o administrador pode bloquear apps externos."
        }
    }

    Text(
        "Teste: lê (só leitura) os e-mails dos últimos 120 dias que falam em nota e sugere notas das avaliações pendentes. " +
            "Nada é gravado sem você conferir. Os e-mails não saem do aparelho nem ficam guardados.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(email, { email = it }, label = { Text("E-mail (ex.: nome@edu.ufes.br)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(matricula, { matricula = it }, label = { Text("Matrícula (acha a sua linha nas listas)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(nome, { nome = it }, label = { Text("Seu nome completo (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(enabled = "@" in email, onClick = {
        prefs.edit().putString("email", email.trim()).putString("matricula", matricula.trim()).putString("nome", nome.trim()).apply()
        conectar(ctx as Activity)
    }, modifier = Modifier.fillMaxWidth()) { Text("Buscar notas no e-mail") }
    estado?.let { Text(it) }

    if (previa) DialogoPreviaEmail(linhas, fechar = { previa = false }) { escolhidas ->
        escopo.launch {
            var n = 0
            for (l in escolhidas) {
                val nota = lerDecimal(l.nota).getOrNull() ?: continue
                val max = l.s.notaMaxima
                if (l.criar) {
                    app.banco.avaliacoes().inserir(
                        Avaliacao(disciplinaId = l.materia.id, nome = l.s.titulo ?: continue, tipo = TipoAvaliacao.TRABALHO,
                            notaMaxima = max ?: BigDecimal.TEN, nota = nota, status = StatusAvaliacao.CORRIGIDA),
                    ); n++; continue
                }
                val a = app.banco.avaliacoes().listaDaDisciplina(l.materia.id).firstOrNull { it.id == l.avaliacaoId } ?: continue
                // "4/5" numa avaliação que vale 10 vira 8.
                val ajustada = if (max == null || max.compareTo(a.notaMaxima) == 0) nota else nota.multiply(a.notaMaxima).divide(max, 4, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
                app.banco.avaliacoes().atualizar(a.copy(nota = ajustada, status = StatusAvaliacao.CORRIGIDA)); n++
            }
            previa = false; estado = "$n nota(s) lançada(s)."
        }
    }
}

@Composable
private fun DialogoPreviaEmail(linhas: List<Linha>, fechar: () -> Unit, aplicar: (List<Linha>) -> Unit) {
    var verSemNota by remember { mutableStateOf(false) }
    val comNota = linhas.filter { it.s.nota != null }
    val semNota = linhas.filter { it.s.nota == null }
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Notas encontradas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Já marquei as que reconheci com segurança. Toque numa linha para ver o e-mail e corrigir.", style = MaterialTheme.typography.bodySmall)
                comNota.groupBy { it.materia.nome }.forEach { (materia, l) ->
                    Text(materia, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
                    l.forEach { CartaoNota(it) }
                }
                if (semNota.isNotEmpty()) {
                    TextButton(onClick = { verSemNota = !verSemNota }) { Text((if (verSemNota) "Esconder" else "Ver") + " ${semNota.size} e-mail(s) sem nota detectada") }
                    if (verSemNota) semNota.forEach { CartaoNota(it) }
                }
            }
        },
        confirmButton = {
            val prontas = linhas.filter { it.marcada && it.pronta }
            TextButton(enabled = prontas.isNotEmpty(), onClick = { aplicar(prontas) }) { Text("Lançar ${prontas.size} nota(s)") }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Cancelar") } },
    )
}

@Composable
private fun CartaoNota(l: Linha) {
    val ctx = LocalContext.current
    val area = LocalClipboardManager.current
    Card {
        Column(Modifier.fillMaxWidth().padding8()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { l.aberta = !l.aberta }) {
                Checkbox(l.marcada, { l.marcada = it }, enabled = l.pronta)
                val nomeAv = if (l.criar) l.s.titulo else l.materia.pendentes.firstOrNull { it.id == l.avaliacaoId }?.nome
                Column(Modifier.weight(1f)) {
                    Text(nomeAv ?: l.s.titulo ?: l.s.email.assunto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (l.criar) Text("nova avaliação", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else if (nomeAv == null) Text("escolha a avaliação", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    l.nota.ifBlank { "—" } + (l.s.notaMaxima?.let { " / ${formatarNota(it)}" } ?: ""),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                )
            }
            if (l.aberta) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("“${l.s.email.assunto}” · ${l.s.email.de}", style = MaterialTheme.typography.bodySmall)
                Text(l.s.trecho.take(200), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!l.s.identificado) Text("A linha não tem sua matrícula nem seu nome: confira se a nota é mesmo sua.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                val opcoes = l.materia.pendentes.map { it.nome } + listOfNotNull(l.s.titulo?.let { "Criar “$it”" })
                Escolha("Avaliação", if (l.criar) "Criar “${l.s.titulo}”" else l.materia.pendentes.firstOrNull { it.id == l.avaliacaoId }?.nome ?: "Escolha…", opcoes) { i ->
                    if (i < l.materia.pendentes.size) { l.avaliacaoId = l.materia.pendentes[i].id; l.criar = false } else l.criar = true
                }
                if (l.criar) Text("Entra como trabalho de peso 1, valendo ${formatarNota(l.s.notaMaxima ?: BigDecimal.TEN)}; ajuste depois na matéria.", style = MaterialTheme.typography.bodySmall)
                CampoDecimal("Nota" + (l.s.notaMaxima?.let { " (de ${formatarNota(it)})" } ?: ""), l.nota, { l.nota = it }, lerDecimal(l.nota).getOrNull() == null, Modifier.fillMaxWidth())
                if (l.s.nota == null) TextButton(onClick = {
                    area.setText(AnnotatedString(prompt(l)))
                    abrirIa(ctx, Ajustes.ia)
                }) { Text("Perguntar ao ${Ajustes.ia.rotulo} (copia o e-mail)") }
            }
        }
    }
}

private fun Modifier.padding8() = this.then(Modifier.padding(8.dp))

private fun prompt(l: Linha) =
    "Este e-mail de professor da matéria \"${l.materia.nome}\" traz notas. Avaliações ainda sem nota: " +
        l.materia.pendentes.joinToString { it.nome } +
        ". Diga qual avaliação e qual a minha nota (de 0 a 10, ou na escala do e-mail), numa linha: Avaliação; Nota. " +
        "Se não der para saber, responda \"não sei\".\n\nAssunto: ${l.s.email.assunto}\n\n${l.s.email.corpo.take(6000)}"
