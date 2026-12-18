package br.ufes.appufes.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import br.ufes.appufes.dominio.CatalogoCurso
import br.ufes.appufes.dominio.LeitorHorario
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.InputStream
import java.time.LocalDate

/** Lê o PDF "Horário Individual" da UFES e cadastra semestre, matérias, horários e aulas previstas. Tudo offline. */
object ImportadorHorario {
    fun lerPdf(ctx: Context, uri: Uri): LeitorHorario.Resultado =
        (ctx.contentResolver.openInputStream(uri) ?: error("Não consegui abrir o arquivo.")).use { lerPdf(ctx, it) }

    fun lerPdf(ctx: Context, entrada: InputStream): LeitorHorario.Resultado {
        PDFBoxResourceLoader.init(ctx.applicationContext)
        val palavras = runCatching { PDDocument.load(entrada) }.getOrElse { throw IllegalArgumentException("O arquivo não é um PDF válido.") }
            .use { doc -> Coletor().apply { sortByPosition = true; getText(doc) }.palavras }
        return LeitorHorario.ler(palavras)
    }

    /** Guarda cada palavra com sua caixa (y cresce para baixo, como na página). */
    private class Coletor : PDFTextStripper() {
        val palavras = mutableListOf<LeitorHorario.Palavra>()
        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
            val p = textPositions.first()
            val u = textPositions.last()
            palavras += LeitorHorario.Palavra(
                text.trim(), p.xDirAdj.toDouble(), (p.yDirAdj - p.heightDir).toDouble(), (u.xDirAdj + u.widthDirAdj).toDouble(), p.yDirAdj.toDouble(),
            )
        }
    }

    data class Resumo(val semestreId: Long, val novasMaterias: Int, val novosHorarios: Int)

    /**
     * Cria (ou reaproveita) o semestre e o define como atual. Matérias que já existem no semestre (mesmo nome) não são
     * duplicadas nem sobrescritas; só ganham carga horária se estiver vazia e os horários que faltarem.
     */
    suspend fun importar(banco: BancoApp, r: LeitorHorario.Resultado, nomeSemestre: String, inicio: LocalDate, fim: LocalDate): Resumo {
        require(!fim.isBefore(inicio)) { "O fim do semestre é antes do início." }
        return banco.withTransaction {
            val sd = banco.semestres()
            val existente = sd.porNome(nomeSemestre.trim())
            val sid = if (existente != null) {
                sd.atualizar(existente.copy(inicio = inicio, fim = fim)); existente.id
            } else {
                sd.inserir(Semestre(nome = nomeSemestre.trim(), inicio = inicio, fim = fim))
            }
            sd.definirAtual(sid)

            val dd = banco.disciplinas()
            val freq = banco.frequencia()
            val jaTem = dd.listaDoSemestre(sid)
            var novasMaterias = 0
            var novosHorarios = 0
            for (m in r.materias) {
                val chave = CatalogoCurso.chave(m.nome)
                val atual = jaTem.firstOrNull { CatalogoCurso.chave(it.nome) == chave }
                val did = when {
                    atual == null -> {
                        novasMaterias++
                        dd.inserir(
                            Disciplina(
                                semestreId = sid, nome = m.nome, codigo = m.catalogo?.codigo ?: "",
                                creditos = m.catalogo?.creditos ?: 0, cargaHoraria = m.cargaHoraria,
                                aulasPorSemana = m.blocos.size, optativa = m.catalogo?.optativa ?: false,
                            ),
                        )
                    }
                    atual.cargaHoraria == 0 -> atual.id.also { dd.atualizar(atual.copy(cargaHoraria = m.cargaHoraria)) }
                    else -> atual.id
                }
                val horarios = freq.listaHorarios(did)
                for (b in m.blocos) {
                    if (horarios.any { it.diaSemana == b.dia && it.inicio == b.inicio && it.fim == b.fim }) continue
                    freq.salvarHorario(
                        Horario(
                            disciplinaId = did, diaSemana = b.dia, inicio = b.inicio, fim = b.fim,
                            unidades = b.horas, vigenciaInicio = inicio, vigenciaFim = fim,
                        ),
                    )
                    novosHorarios++
                }
            }
            Resumo(sid, novasMaterias, novosHorarios)
        }
    }
}
