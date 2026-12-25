package br.ufes.appufes.ui.telas

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.EventosAgenda
import br.ufes.appufes.dominio.Ics
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorNotas
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Exporta o boletim em PDF e as avaliações com data em .ics. O arquivo vai para onde você escolher. */
@Composable
fun PainelExportar(banco: BancoApp) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    fun aviso(ok: Boolean, o: String) = Toast.makeText(ctx, if (ok) "$o salvo" else "Não deu para salvar o $o", Toast.LENGTH_SHORT).show()
    val ics = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/calendar")) { uri ->
        if (uri != null) escopo.launch {
            aviso(runCatching {
                withContext(Dispatchers.IO) {
                    val nomes = banco.disciplinas().todas().associate { it.id to it.nome }
                    val provas = banco.avaliacoes().todas().first().filter { it.data != null && it.disciplinaId in nomes }
                        .map { EventosAgenda.Prova(nomes.getValue(it.disciplinaId), it.nome, it.tipo.rotulo, it.data!!, it.observacoes) }
                    ctx.contentResolver.openOutputStream(uri)!!.use { it.write(Ics.gerar(provas).toByteArray()) }
                }
            }.isSuccess, "calendário")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val boletim = salvarBoletim(banco)
        BotaoNeutro(onClick = boletim) { Text("Boletim (PDF)") }
        BotaoNeutro(onClick = { ics.launch("avaliacoes.ics") }) { Text("Avaliações (.ics)") }
    }
    Text("O .ics leva as avaliações com data e abre em qualquer agenda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Abre a escolha do lugar e grava o boletim em PDF. */
@Composable
fun salvarBoletim(banco: BancoApp): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { gravarBoletim(ctx, banco, uri) } }.isSuccess
            Toast.makeText(ctx, if (ok) "boletim salvo" else "Não deu para salvar o boletim", Toast.LENGTH_SHORT).show()
        }
    }
    return { pdf.launch("boletim-${LocalDate.now()}.pdf") }
}

/** Boletim A4: por semestre, nota final real; matéria em curso mostra a média parcial marcada como parcial. */
private suspend fun gravarBoletim(ctx: Context, banco: BancoApp, uri: Uri) {
    val semestres = banco.semestres().todos().first().sortedBy { it.nome }
    val disciplinas = banco.disciplinas().todas()
    val doc = PdfDocument()
    val normal = Paint().apply { textSize = 10f }
    val negrito = Paint().apply { textSize = 10f; typeface = Typeface.DEFAULT_BOLD }
    val titulo = Paint().apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD }
    var n = 0
    var pagina = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create())
    var y = 50f
    fun linha(alto: Float = 15f) {
        y += alto
        if (y > 800f) { doc.finishPage(pagina); pagina = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create()); y = 50f }
    }
    fun texto(t: String, x: Float, p: Paint = normal) = pagina.canvas.drawText(t, x, y, p)
    texto("Boletim · Engenharia Elétrica", 40f, titulo); linha(18f)
    texto("Gerado pelo app em ${LocalDate.now().format(DATA_LONGA)}. Documento pessoal, não oficial.", 40f); linha(14f)
    texto("CR geral: ${crTexto(MotorCR.calcular(disciplinas.mapNotNull(::tentativaCr)))} (truncado em 2 casas)", 40f, negrito); linha(24f)
    for (s in semestres) {
        val ds = disciplinas.filter { it.semestreId == s.id }.sortedBy { it.nome }
        if (ds.isEmpty()) continue
        val avs = banco.avaliacoes().doSemestre(s.id).first()
        val cats = banco.categorias().doSemestre(s.id).first()
        val ext = banco.categorias().extrasDoSemestre(s.id).first()
        texto("Semestre ${s.nome}", 40f, negrito)
        texto("CR do semestre ${crTexto(MotorCR.calcular(ds.mapNotNull(::tentativaCr)))}", 380f, negrito); linha()
        texto("Matéria", 40f, negrito); texto("Cr", 330f, negrito); texto("Situação", 360f, negrito); texto("Nota", 500f, negrito); linha()
        for (d in ds) {
            val nota = when {
                d.notaFinal != null -> formatarNota(d.notaFinal)
                d.situacao == SituacaoDisciplina.CURSANDO -> MotorNotas.calcular(avs.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, cats, ext))
                    .mediaParcial?.let { formatarNota(it) + " (parcial)" } ?: "—"
                else -> "—"
            }
            texto(d.nome.take(52), 40f); texto("${d.creditos}", 330f); texto(d.situacao.rotulo, 360f); texto(nota, 500f); linha()
        }
        linha(10f)
    }
    doc.finishPage(pagina)
    ctx.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
    doc.close()
}

/** Abre a escolha do lugar e grava a lista de professores em PDF. */
@Composable
fun salvarProfessores(): (List<LinhaProfessor>) -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    var linhas by remember { mutableStateOf(emptyList<LinhaProfessor>()) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { gravarProfessores(ctx, linhas, uri) } }.isSuccess
            Toast.makeText(ctx, if (ok) "lista salva" else "Não deu para salvar a lista", Toast.LENGTH_SHORT).show()
        }
    }
    return { linhas = it; pdf.launch("professores.pdf") }
}

private fun gravarProfessores(ctx: Context, linhas: List<LinhaProfessor>, uri: Uri) {
    val doc = PdfDocument()
    var pagina: PdfDocument.Page? = null
    var n = 0
    fun tinta(negrito: Boolean, tamanho: Float) = Paint().apply { textSize = tamanho; if (negrito) typeface = Typeface.DEFAULT_BOLD }
    desenharProfessores(object : FolhaPdf {
        override fun novaPagina() { pagina?.let(doc::finishPage); pagina = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create()) }
        override fun texto(t: String, x: Float, y: Float, negrito: Boolean, tamanho: Float) = pagina!!.canvas.drawText(t, x, y, tinta(negrito, tamanho))
        override fun largura(t: String, negrito: Boolean, tamanho: Float) = tinta(negrito, tamanho).measureText(t)
        override fun risco(y: Float) = pagina!!.canvas.drawLine(40f, y, 555f, y, Paint().apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 0.6f })
    }, linhas, LocalDate.now().format(DATA_LONGA))
    pagina?.let(doc::finishPage)
    ctx.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
    doc.close()
}

/** Mensagem nova no app do Gmail; sem ele, no Gmail do navegador. */
fun escreverNoGmail(ctx: Context, email: String) {
    fun abrir(i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    abrir(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", email, null)).setPackage("com.google.android.gm"))
        .onFailure { abrir(Intent(Intent.ACTION_VIEW, Uri.parse("https://mail.google.com/mail/?view=cm&fs=1&to=" + Uri.encode(email)))) }
}
