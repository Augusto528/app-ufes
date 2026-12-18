package br.ufes.appufes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.ufes.appufes.dominio.ItemAvaliacao
import br.ufes.appufes.dominio.MetodoMedia
import br.ufes.appufes.dominio.RegraAprovacao
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.dominio.TipoAvaliacao
import java.math.BigDecimal
import java.time.LocalDate

@Entity(tableName = "semestre", indices = [Index(value = ["nome"], unique = true)])
data class Semestre(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Ex.: "2026/2". */
    val nome: String,
    val inicio: LocalDate? = null,
    val fim: LocalDate? = null,
    val atual: Boolean = false,
)

enum class SituacaoDisciplina(val rotulo: String) {
    CURSANDO("Cursando"),
    APROVADO("Aprovado"),
    REPROVADO_NOTA("Reprovado por nota"),
    REPROVADO_FALTA("Reprovado por falta"),
    TRANCADO("Trancado"),
    DISPENSADO("Dispensado"),
}

@Entity(
    tableName = "disciplina",
    foreignKeys = [
        ForeignKey(
            entity = Semestre::class,
            parentColumns = ["id"],
            childColumns = ["semestreId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("semestreId"), Index("codigo")],
)
data class Disciplina(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semestreId: Long,
    val nome: String,
    /** Código da UFES, ex.: ELE15971. Cursar de novo gera outra linha com o mesmo código. */
    val codigo: String = "",
    val professor: String = "",
    val creditos: Int = 0,
    /** Carga horária total, em horas-aula. */
    val cargaHoraria: Int = 0,
    val aulasPorSemana: Int? = null,
    val duracaoAulaMin: Int? = null,
    val sala: String = "",
    /** Limite de faltas em horas-aula; nulo = 25% da carga horária (frequência mínima de 75%, Regimento Geral da UFES). */
    val limiteFaltas: Int? = null,
    val situacao: SituacaoDisciplina = SituacaoDisciplina.CURSANDO,
    /** Nota final lançada (0 a 10), guardada como decimal exato. */
    val notaFinal: BigDecimal? = null,
    val optativa: Boolean = false,
    val arquivada: Boolean = false,
    val observacoes: String = "",
    @ColumnInfo(defaultValue = "'PONDERADA'") val metodoMedia: MetodoMedia = MetodoMedia.PONDERADA,
    @ColumnInfo(defaultValue = "'7'") val mediaAprovacao: BigDecimal = BigDecimal("7"),
    @ColumnInfo(defaultValue = "1") val temProvaFinal: Boolean = true,
    @ColumnInfo(defaultValue = "'5'") val mediaMinimaFinal: BigDecimal = BigDecimal("5"),
    /** Limites da conta (ver ConfigNotas). */
    @ColumnInfo(defaultValue = "0") val limitarAvaliacao: Boolean = false,
    @ColumnInfo(defaultValue = "1") val limitarCategoria: Boolean = true,
    @ColumnInfo(defaultValue = "1") val limitarMedia: Boolean = true,
) {
    /** Entra no CR: aprovada ou reprovada (reprovação por falta sem nota conta 0). Cursando, trancada e dispensada não entram. */
    val contaNoCr: Boolean get() = situacao == SituacaoDisciplina.APROVADO || situacao == SituacaoDisciplina.REPROVADO_NOTA ||
        situacao == SituacaoDisciplina.REPROVADO_FALTA

    val limiteFaltasEfetivo: Int get() = limiteFaltas ?: (cargaHoraria / 4)
    val regra: RegraAprovacao get() = RegraAprovacao(metodoMedia, mediaAprovacao, temProvaFinal, mediaMinimaFinal)
}

@Entity(
    tableName = "avaliacao",
    foreignKeys = [
        ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("disciplinaId")],
)
data class Avaliacao(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long,
    val nome: String,
    val tipo: TipoAvaliacao = TipoAvaliacao.PROVA,
    val data: LocalDate? = null,
    val peso: BigDecimal = BigDecimal.ONE,
    val notaMaxima: BigDecimal = BigDecimal.TEN,
    /** Nulo = sem nota ainda (nunca é tratado como zero). */
    val nota: BigDecimal? = null,
    val status: StatusAvaliacao = StatusAvaliacao.PENDENTE,
    val observacoes: String = "",
    /** Categoria da matéria; nula = conta sozinha com o próprio peso. */
    val categoriaId: Long? = null,
) {
    fun item() = ItemAvaliacao(id, tipo, peso, notaMaxima, nota, status, categoriaId)
}
