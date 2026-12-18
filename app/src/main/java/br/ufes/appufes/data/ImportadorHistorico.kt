package br.ufes.appufes.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import br.ufes.appufes.dominio.LeitorHistorico
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.InputStream

/** Lê o PDF "Histórico Acadêmico" da UFES e atualiza notas, situação, créditos e CH das matérias. Offline. */
object ImportadorHistorico {
    fun lerPdf(ctx: Context, uri: Uri): LeitorHistorico.Resultado =
        (ctx.contentResolver.openInputStream(uri) ?: error("Não consegui abrir o arquivo.")).use { lerPdf(ctx, it) }

    fun lerPdf(ctx: Context, entrada: InputStream): LeitorHistorico.Resultado {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val texto = runCatching { PDDocument.load(entrada) }.getOrElse { throw IllegalArgumentException("O arquivo não é um PDF válido.") }
            .use { doc -> ComColunas().apply { sortByPosition = true }.getText(doc) }
        return LeitorHistorico.ler(texto)
    }

    /** TAB antes das palavras da metade direita da página: separa o fim do nome da matéria do nome do professor. */
    private class ComColunas : PDFTextStripper() {
        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val p = textPositions?.firstOrNull()
            if (p != null && p.xDirAdj > p.pageWidth * 0.55f) output.write("\t")
            super.writeString(text, textPositions)
        }
    }

    fun situacao(sigla: String) = PlanoHistorico.situacao(sigla)

    suspend fun planejar(banco: BancoApp, r: LeitorHistorico.Resultado) = PlanoHistorico.planejar(banco.semestres(), banco.disciplinas(), r)

    suspend fun aplicar(banco: BancoApp, mudancas: List<PlanoHistorico.Mudanca>): Int =
        banco.withTransaction { PlanoHistorico.aplicar(banco.semestres(), banco.disciplinas(), mudancas) }
}
