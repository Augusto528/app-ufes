package br.ufes.appufes.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import br.ufes.appufes.dominio.LeitorPlano
import br.ufes.appufes.dominio.MetodoMedia
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import kotlinx.coroutines.flow.first

/** Lê o PDF do Plano de Ensino e cria as avaliações da matéria com os pesos do plano. Offline. */
object ImportadorPlano {
    fun lerTexto(ctx: Context, uri: Uri): String =
        (ctx.contentResolver.openInputStream(uri) ?: error("Não consegui abrir o arquivo.")).use { lerTexto(ctx, it) }

    fun lerTexto(ctx: Context, entrada: InputStream): String {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        return runCatching { PDDocument.load(entrada) }.getOrElse { throw IllegalArgumentException("O arquivo não é um PDF válido.") }
            .use { doc -> PDFTextStripper().apply { sortByPosition = true }.getText(doc) }
    }

    /**
     * Cria as avaliações que ainda não existem (pelo nome), aplica a média de aprovação do plano e guarda o resto do plano.
     * Avaliação que já existe só recebe o peso do plano (e o assunto, se vazio). Professor, créditos e CH só são preenchidos se estiverem vazios. Devolve quantas avaliações criou.
     */
    suspend fun aplicar(banco: BancoApp, disciplinaId: Long, r: LeitorPlano.Resultado): Int = banco.withTransaction {
        val d = banco.disciplinas().porId(disciplinaId) ?: error("Matéria não encontrada.")
        val e = r.extras
        banco.disciplinas().atualizar(
            d.copy(
                metodoMedia = if (r.avaliacoes.isNotEmpty()) MetodoMedia.PONDERADA else d.metodoMedia,
                mediaAprovacao = r.mediaAprovacao ?: d.mediaAprovacao,
                professor = d.professor.ifBlank { e.professor.orEmpty() },
                creditos = if (d.creditos == 0) e.creditos ?: 0 else d.creditos,
                cargaHoraria = if (d.cargaHoraria == 0) e.cargaHoraria ?: 0 else d.cargaHoraria,
            ),
        )
        val existentes = banco.avaliacoes().listaDaDisciplina(disciplinaId).associateBy { it.nome.trim().uppercase() }
        var criadas = 0
        for (a in r.avaliacoes) {
            val assunto = e.assuntos[a.nome].orEmpty()
            val ja = existentes[a.nome.uppercase()]
            if (ja != null) {
                // O peso vem do plano (senão a média mistura pesos); nota e o que você escreveu ficam.
                banco.avaliacoes().atualizar(ja.copy(peso = a.peso, observacoes = ja.observacoes.ifBlank { assunto }, data = ja.data ?: r.datas[a.nome]))
                continue
            }
            banco.avaliacoes().inserir(Avaliacao(disciplinaId = disciplinaId, nome = a.nome, tipo = a.tipo, peso = a.peso, observacoes = assunto, data = r.datas[a.nome]))
            criadas++
        }
        val anterior = banco.planos().observar(disciplinaId).first()
        banco.planos().salvar(
            PlanoEnsino(
                topicosRevisados = anterior?.topicosRevisados.orEmpty(), // reimportar não apaga o checklist
                disciplinaId = disciplinaId,
                turma = e.turma.orEmpty(),
                horasTeoria = e.distribuicao?.first, horasExercicio = e.distribuicao?.second, horasLaboratorio = e.distribuicao?.third,
                preRequisitos = e.preRequisitos.joinToString("\n"),
                topicos = e.topicos.joinToString("\n") { (t, h) -> "$t\t${h ?: ""}" },
                formulaFinal = e.formulaFinal.orEmpty(),
                pontosExtras = e.pontosExtras.orEmpty(),
                bibliografia = e.bibliografia.orEmpty(),
            ),
        )
        criadas
    }
}
