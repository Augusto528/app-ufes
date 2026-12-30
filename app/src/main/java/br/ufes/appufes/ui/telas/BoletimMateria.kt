package br.ufes.appufes.ui.telas

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorNotas
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Linhas do boletim de uma matéria: já em texto, para o desenho não depender do banco. */
class LinhaBoletim(val avaliacao: String, val data: String, val peso: String, val nota: String)

fun desenharBoletimMateria(folha: FolhaPdf, materia: String, semestre: String, resumo: List<String>, linhas: List<LinhaBoletim>, hoje: String) {
    val x = listOf(40f, 300f, 390f, 460f)
    var y = 50f
    fun cabecalho() {
        listOf("Avaliação", "Data", "Peso", "Nota").forEachIndexed { i, t -> folha.texto(t, x[i], y, true, 10f) }
        folha.risco(y + 5f); y += 18f
    }
    folha.novaPagina()
    folha.texto(materia, 40f, y, true, 16f); y += 18f
    folha.texto("Semestre $semestre · gerado pelo app em $hoje. Documento pessoal, não oficial.", 40f, y, false, 9f); y += 22f
    resumo.forEach { folha.texto(it, 40f, y, false, 11f); y += 16f }
    y += 10f
    cabecalho()
    for (l in linhas) {
        if (y > 800f) { folha.novaPagina(); y = 50f; cabecalho() }
        val nome = quebrarTexto(l.avaliacao, 250f) { folha.largura(it, false, 10f) }.firstOrNull().orEmpty()
        folha.texto(nome, x[0], y, false, 10f); folha.texto(l.data, x[1], y, false, 10f)
        folha.texto(l.peso, x[2], y, false, 10f); folha.texto(l.nota, x[3], y, false, 10f); y += 15f
    }
}

/** Abre a escolha do lugar e grava o boletim da matéria [id] em PDF. */
@Composable
fun salvarBoletimMateria(banco: BancoApp, id: Long, nome: String): () -> Unit {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) escopo.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { gravarBoletimMateria(ctx, banco, id, uri) } }.isSuccess
            Toast.makeText(ctx, if (ok) "boletim salvo" else "Não deu para salvar o boletim", Toast.LENGTH_SHORT).show()
        }
    }
    return { pdf.launch("boletim-${nome.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').lowercase()}.pdf") }
}

private suspend fun gravarBoletimMateria(ctx: Context, banco: BancoApp, id: Long, uri: Uri) {
    val d = banco.disciplinas().porId(id) ?: error("matéria não existe")
    val semestre = banco.semestres().porId(d.semestreId)?.nome.orEmpty()
    val avs = banco.avaliacoes().daDisciplina(id).first().sortedWith(compareBy({ it.data == null }, { it.data }))
    val r = MotorNotas.calcular(avs.map { it.item() }, d.regra, config = configNotas(d, banco.categorias().daDisciplina(id).first(), banco.categorias().extras(id).first()))
    val resumo = buildList {
        add("Créditos: ${d.creditos} · Situação: ${d.situacao.rotulo}")
        add(d.notaFinal?.let { "Nota final: ${formatarNota(it)}" } ?: "Média parcial (só o que já foi corrigido): ${r.mediaParcial?.let { formatarNota(it) } ?: "—"}")
        add("Média de aprovação: ${formatarNota(d.mediaAprovacao)}")
    }
    val linhas = avs.map { a ->
        LinhaBoletim(a.nome, a.data?.format(DATA_CURTA).orEmpty(), formatarNota(a.peso), a.nota?.let { formatarNota(it) + " / " + formatarNota(a.notaMaxima) } ?: "sem nota")
    }
    val doc = PdfDocument()
    var pagina: PdfDocument.Page? = null
    var n = 0
    fun tinta(negrito: Boolean, tamanho: Float) = Paint().apply { textSize = tamanho; if (negrito) typeface = Typeface.DEFAULT_BOLD }
    desenharBoletimMateria(object : FolhaPdf {
        override fun novaPagina() { pagina?.let(doc::finishPage); pagina = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create()) }
        override fun texto(t: String, x: Float, y: Float, negrito: Boolean, tamanho: Float) = pagina!!.canvas.drawText(t, x, y, tinta(negrito, tamanho))
        override fun largura(t: String, negrito: Boolean, tamanho: Float) = tinta(negrito, tamanho).measureText(t)
        override fun risco(y: Float) = pagina!!.canvas.drawLine(40f, y, 555f, y, Paint().apply { color = 0xFFCCCCCC.toInt(); strokeWidth = 0.6f })
    }, d.nome, semestre, resumo, linhas, LocalDate.now().format(DATA_LONGA))
    pagina?.let(doc::finishPage)
    ctx.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
    doc.close()
}
