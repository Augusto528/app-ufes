package br.ufes.appufes.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Informações do plano de ensino importado, uma linha por matéria. Campo vazio/nulo = o plano não traz (não é mostrado).
 * Listas em texto, uma entrada por linha; tópico = "nome<TAB>horas".
 */
@Entity(
    tableName = "plano_ensino",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
)
data class PlanoEnsino(
    @PrimaryKey val disciplinaId: Long,
    val turma: String = "",
    val horasTeoria: Int? = null,
    val horasExercicio: Int? = null,
    val horasLaboratorio: Int? = null,
    val preRequisitos: String = "",
    val topicos: String = "",
    val formulaFinal: String = "",
    val pontosExtras: String = "",
    val bibliografia: String = "",
    /** Checklist de estudo: números (a partir de 0) dos tópicos já revisados, separados por vírgula. */
    @ColumnInfo(defaultValue = "") val topicosRevisados: String = "",
) {
    val revisados: Set<Int> get() = topicosRevisados.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    fun alternarRevisado(i: Int) = copy(topicosRevisados = (if (i in revisados) revisados - i else revisados + i).sorted().joinToString(","))

    val listaPreRequisitos get() = preRequisitos.lines().filter { it.isNotBlank() }
    val listaTopicos get() = topicos.lines().filter { it.isNotBlank() }.map { it.substringBefore('\t') to it.substringAfter('\t', "").toIntOrNull() }
}

@Dao
interface PlanoEnsinoDao {
    @Query("SELECT * FROM plano_ensino WHERE disciplinaId = :id")
    fun observar(id: Long): Flow<PlanoEnsino?>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun salvar(p: PlanoEnsino)
}
