package br.ufes.appufes.desktop

import br.ufes.appufes.ui.telas.DATA_LONGA
import br.ufes.appufes.ui.telas.FolhaPdf
import br.ufes.appufes.ui.telas.LinhaProfessor
import br.ufes.appufes.ui.telas.desenharProfessores
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import java.time.LocalDate

/** Lista de professores em PDF, com o mesmo desenho do celular (ProfessoresPdf.kt), no PDFBox. */
object ProfessoresPc {
    fun gravar(linhas: List<LinhaProfessor>, destino: File) = PDDocument().use { doc ->
        var cs: PDPageContentStream? = null
        fun fonte(negrito: Boolean) = if (negrito) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA
        // O PDFBox só aceita caracteres da fonte padrão (WinAnsi): o que não couber vira "?".
        fun limpo(t: String) = t.map { ch -> runCatching { PDType1Font.HELVETICA.encode(ch.toString()); ch }.getOrDefault('?') }.joinToString("")
        desenharProfessores(object : FolhaPdf {
            override fun novaPagina() { cs?.close(); val p = PDPage(PDRectangle.A4); doc.addPage(p); cs = PDPageContentStream(doc, p) }
            override fun texto(t: String, x: Float, y: Float, negrito: Boolean, tamanho: Float) {
                cs!!.run { beginText(); setFont(fonte(negrito), tamanho); newLineAtOffset(x, 842f - y); showText(limpo(t)); endText() }
            }
            override fun largura(t: String, negrito: Boolean, tamanho: Float) = fonte(negrito).getStringWidth(limpo(t)) / 1000 * tamanho
            override fun risco(y: Float) { cs!!.run { setStrokingColor(0.8f); setLineWidth(0.6f); moveTo(40f, 842f - y); lineTo(555f, 842f - y); stroke() } }
        }, linhas, LocalDate.now().format(DATA_LONGA))
        cs?.close()
        doc.save(destino)
    }
}
