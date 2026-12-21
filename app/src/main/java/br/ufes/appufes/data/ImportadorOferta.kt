package br.ufes.appufes.data

import android.content.Context
import android.net.Uri
import br.ufes.appufes.dominio.LeitorOferta
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream

/** Lê o PDF "Relatório Oferta" da UFES (offline) e guarda a oferta do semestre. */
object ImportadorOferta {
    fun lerPdf(ctx: Context, uri: Uri): LeitorOferta.Oferta =
        (ctx.contentResolver.openInputStream(uri) ?: error("Não consegui abrir o arquivo.")).use { lerPdf(ctx, it) }

    fun lerPdf(ctx: Context, entrada: InputStream): LeitorOferta.Oferta {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val texto = runCatching { PDDocument.load(entrada) }.getOrElse { throw IllegalArgumentException("O arquivo não é um PDF válido.") }
            .use { doc -> PDFTextStripper().apply { sortByPosition = true }.getText(doc) }
        val o = LeitorOferta.ler(texto.lines())
        require(o.disciplinas.isNotEmpty()) { "Não achei disciplinas. É o PDF \"Oferta de Disciplinas por Curso\" do Portal do Aluno?" }
        return o
    }

    suspend fun salvar(banco: BancoApp, o: LeitorOferta.Oferta, anterior: OfertaSalva?) = Oferta.salvar(banco.ofertas(), o, anterior)
}
