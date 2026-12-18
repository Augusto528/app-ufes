package br.ufes.appufes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import br.ufes.appufes.dominio.AulaFrequencia
import br.ufes.appufes.dominio.Chamada
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "horario",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("disciplinaId")],
)
data class Horario(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long,
    val diaSemana: DayOfWeek,
    val inicio: LocalTime,
    val fim: LocalTime,
    val sala: String = "",
    /** Faltas (horas-aula) que um encontro vale. */
    val unidades: Int,
    val vigenciaInicio: LocalDate,
    val vigenciaFim: LocalDate,
) {
    companion object {
        /** Sugestão: uma falta por hora (60 min) de aula, arredondada, mínimo 1 (Augusto). O usuário confirma no cadastro. */
        fun unidadesSugeridas(inicio: LocalTime, fim: LocalTime): Int =
            (Duration.between(inicio, fim).toMinutes().toDouble() / 60).let { Math.round(it).toInt() }.coerceAtLeast(1)
    }
}

enum class TipoAula(val rotulo: String) { NORMAL("Aula"), EXTRA("Aula extra"), REPOSICAO("Reposição") }

@Entity(
    tableName = "aula",
    foreignKeys = [
        ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Horario::class, parentColumns = ["id"], childColumns = ["horarioId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("disciplinaId"), Index(value = ["horarioId", "data"], unique = true), Index("data")],
)
data class Aula(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long,
    /** Nulo para aula extra/reposição ou se o horário foi removido depois do registro. */
    val horarioId: Long? = null,
    val data: LocalDate,
    val inicio: LocalTime,
    val fim: LocalTime,
    val unidades: Int,
    val tipo: TipoAula = TipoAula.NORMAL,
    val estado: EstadoAula = EstadoAula.PREVISTA,
    val participei: Boolean? = null,
    val chamada: Chamada? = null,
    val faltaManual: Boolean? = null,
    val observacoes: String = "",
) {
    fun info() = AulaFrequencia(data, fim, unidades, estado, participei, chamada, faltaManual)
}

@Entity(tableName = "feriado")
data class Feriado(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descricao: String,
    val inicio: LocalDate,
    val fim: LocalDate,
)

@Dao
interface FrequenciaDao {
    @Query("SELECT * FROM horario WHERE disciplinaId = :disciplinaId ORDER BY diaSemana, inicio")
    fun horarios(disciplinaId: Long): Flow<List<Horario>>

    @Query("SELECT h.* FROM horario h JOIN disciplina d ON d.id = h.disciplinaId WHERE d.semestreId = :semestreId AND d.arquivada = 0 ORDER BY h.diaSemana, h.inicio")
    fun horariosDoSemestre(semestreId: Long): Flow<List<Horario>>

    @Query("SELECT * FROM horario")
    suspend fun todosHorarios(): List<Horario>

    @Query("SELECT * FROM horario WHERE disciplinaId = :disciplinaId")
    suspend fun listaHorarios(disciplinaId: Long): List<Horario>

    @Query("SELECT * FROM aula WHERE disciplinaId = :disciplinaId ORDER BY data DESC, inicio DESC")
    fun aulas(disciplinaId: Long): Flow<List<Aula>>

    @Query("SELECT a.* FROM aula a JOIN disciplina d ON d.id = a.disciplinaId WHERE d.semestreId = :semestreId AND d.arquivada = 0 ORDER BY a.data, a.inicio")
    fun aulasDoSemestre(semestreId: Long): Flow<List<Aula>>

    @Query("SELECT * FROM feriado ORDER BY inicio")
    fun feriados(): Flow<List<Feriado>>

    @Query("SELECT * FROM feriado")
    suspend fun listaFeriados(): List<Feriado>

    @Insert suspend fun inserirHorario(h: Horario): Long
    @Update suspend fun atualizarHorario(h: Horario)
    @Delete suspend fun excluirHorario(h: Horario)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun inserirAulas(a: List<Aula>)
    @Insert suspend fun inserirAula(a: Aula): Long
    @Update suspend fun atualizarAula(a: Aula)
    @Delete suspend fun excluirAula(a: Aula)

    @Insert suspend fun inserirFeriado(f: Feriado): Long
    @Delete suspend fun excluirFeriado(f: Feriado)

    /** Só apaga aulas ainda sem nenhum registro seu: registros nunca são perdidos. */
    @Query("DELETE FROM aula WHERE horarioId = :horarioId AND estado = 'PREVISTA' AND participei IS NULL AND chamada IS NULL AND faltaManual IS NULL AND observacoes = ''")
    suspend fun apagarPrevistasSemRegistro(horarioId: Long)

    @Query("DELETE FROM aula WHERE horarioId IS NOT NULL AND data BETWEEN :inicio AND :fim AND estado = 'PREVISTA' AND participei IS NULL AND chamada IS NULL AND faltaManual IS NULL AND observacoes = ''")
    suspend fun apagarPrevistasSemRegistroEntre(inicio: LocalDate, fim: LocalDate)

    @Transaction
    suspend fun salvarHorario(h: Horario): Long {
        val id = if (h.id == 0L) inserirHorario(h) else h.id.also { atualizarHorario(h); apagarPrevistasSemRegistro(it) }
        gerarAulas(h.copy(id = id), listaFeriados())
        return id
    }

    @Transaction
    suspend fun removerHorario(h: Horario) {
        apagarPrevistasSemRegistro(h.id)
        excluirHorario(h)
    }

    @Transaction
    suspend fun adicionarFeriado(f: Feriado) {
        inserirFeriado(f)
        apagarPrevistasSemRegistroEntre(f.inicio, f.fim)
    }

    @Transaction
    suspend fun removerFeriado(f: Feriado) {
        excluirFeriado(f)
        val feriados = listaFeriados()
        todosHorarios().forEach { gerarAulas(it, feriados) }
    }

    /** Cria as aulas previstas que faltam (não duplica: índice único por horário e data). */
    @Transaction
    suspend fun gerarAulas(h: Horario, feriados: List<Feriado>) {
        val datas = MotorFrequencia.datasPrevistas(
            MotorFrequencia.HorarioSemanal(h.id, h.diaSemana, h.vigenciaInicio, h.vigenciaFim),
            feriados.map { MotorFrequencia.Bloqueio(it.inicio, it.fim) },
        )
        inserirAulas(datas.map { Aula(disciplinaId = h.disciplinaId, horarioId = h.id, data = it, inicio = h.inicio, fim = h.fim, unidades = h.unidades) })
    }
}
