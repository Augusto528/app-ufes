package br.ufes.appufes.desktop

import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.ui.telas.DATA_LONGA
import br.ufes.appufes.ui.telas.crTexto
import br.ufes.appufes.ui.telas.formatarNota
import br.ufes.appufes.ui.telas.tentativaCr
import kotlinx.coroutines.flow.first
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import java.time.LocalDate

/** Boletim A4 igual ao do celular (Desempenho.kt › gravarBoletim), desenhado com o PDFBox. */
object BoletimPc {
    suspend fun gravar(banco: BancoPc, destino: File) {
        val semestres = banco.semestres().todos().first().sortedBy { it.nome }
        val disciplinas = banco.disciplinas().todas()
        PDDocument().use { doc ->
            var cs: PDPageContentStream? = null
            var y = 0f
            fun pagina() { cs?.close(); val p = PDPage(PDRectangle.A4); doc.addPage(p); cs = PDPageContentStream(doc, p); y = 790f }
            fun linha(alto: Float = 15f) { y -= alto; if (y < 50f) pagina() }
            // O PDFBox só aceita caracteres da fonte padrão (WinAnsi): o que não couber vira "?".
            fun texto(t: String, x: Float, negrito: Boolean = false, tam: Float = 10f) {
                val c = cs!!
                c.beginText(); c.setFont(if (negrito) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA, tam); c.newLineAtOffset(x, y)
                c.showText(t.map { ch -> runCatching { PDType1Font.HELVETICA.encode(ch.toString()); ch }.getOrDefault('?') }.joinToString("")); c.endText()
            }
            pagina()
            texto("Boletim · Engenharia Elétrica", 40f, true, 16f); linha(18f)
            texto("Gerado pelo app em ${LocalDate.now().format(DATA_LONGA)}. Documento pessoal, não oficial.", 40f); linha(14f)
            texto("CR geral: ${crTexto(MotorCR.calcular(disciplinas.mapNotNull(::tentativaCr)))} (truncado em 2 casas)", 40f, true); linha(24f)
            for (s in semestres) {
                val ds = disciplinas.filter { it.semestreId == s.id }.sortedBy { it.nome }
                if (ds.isEmpty()) continue
                val avs = banco.avaliacoes().doSemestre(s.id).first()
                val cats = banco.categorias().doSemestre(s.id).first()
                val ext = banco.categorias().extrasDoSemestre(s.id).first()
                texto("Semestre ${s.nome}", 40f, true)
                texto("CR do semestre ${crTexto(MotorCR.calcular(ds.mapNotNull(::tentativaCr)))}", 380f, true); linha()
                texto("Matéria", 40f, true); texto("Cr", 330f, true); texto("Situação", 360f, true); texto("Nota", 500f, true); linha()
                for (d in ds) {
                    val nota = when {
                        d.notaFinal != null -> formatarNota(d.notaFinal!!)
                        d.situacao == SituacaoDisciplina.CURSANDO -> MotorNotas.calcular(avs.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, cats, ext))
                            .mediaParcial?.let { formatarNota(it) + " (parcial)" } ?: "—"
                        else -> "—"
                    }
                    texto(d.nome.take(52), 40f); texto("${d.creditos}", 330f); texto(d.situacao.rotulo, 360f); texto(nota, 500f); linha()
                }
                linha(10f)
            }
            cs?.close()
            doc.save(destino)
        }
    }
}
