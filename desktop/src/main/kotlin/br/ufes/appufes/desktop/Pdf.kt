package br.ufes.appufes.desktop

import br.ufes.appufes.dominio.LeitorHistorico
import br.ufes.appufes.dominio.LeitorOferta
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.io.File

/** Mesma leitura de PDF do celular (ImportadorOferta e ImportadorHistorico), com o PDFBox de PC. */
object Pdf {
    private fun texto(f: File, stripper: PDFTextStripper): String =
        runCatching { PDDocument.load(f) }.getOrElse { throw IllegalArgumentException("O arquivo não é um PDF válido.") }
            .use { stripper.apply { sortByPosition = true }.getText(it) }

    fun oferta(f: File): LeitorOferta.Oferta {
        val o = LeitorOferta.ler(texto(f, PDFTextStripper()).lines())
        require(o.disciplinas.isNotEmpty()) { "Não achei disciplinas. É o PDF \"Oferta de Disciplinas por Curso\" do Portal do Aluno?" }
        return o
    }

    fun historico(f: File): LeitorHistorico.Resultado = LeitorHistorico.ler(texto(f, ComColunas()))

    /** TAB antes das palavras da metade direita da página: separa o fim do nome da matéria do nome do professor. */
    private class ComColunas : PDFTextStripper() {
        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val p = textPositions?.firstOrNull()
            if (p != null && p.xDirAdj > p.pageWidth * 0.55f) output.write("\t")
            super.writeString(text, textPositions)
        }
    }
}
