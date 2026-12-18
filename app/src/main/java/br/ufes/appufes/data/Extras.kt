package br.ufes.appufes.data

import androidx.room.ColumnInfo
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
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Matéria escolhida no planejador do próximo semestre (nome da matriz) e os horários que você digitou. */
@Entity(tableName = "plano_matricula")
data class PlanoMatricula(@PrimaryKey val nome: String, val horarios: String = "")

/** Atividade complementar; [arquivo] = certificado copiado para o app (nome do arquivo em files/anexos). */
@Entity(tableName = "atividade_complementar")
data class AtividadeComplementar(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descricao: String,
    val categoria: String = "",
    val horas: Int,
    val data: LocalDate? = null,
    val arquivo: String = "",
)


/**
 * Anexo: texto e arquivos (fotos do quadro, PDF das anotações do tablet, listas...). [disciplinaId] nulo = anexo geral.
 * [dataAula]: a aula a que ele se refere. [arquivo] é do formato antigo (um arquivo só): a migração 9→10 o leva para [ArquivoAnexo].
 */
@Entity(
    tableName = "anotacao",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("disciplinaId")],
)
data class Anotacao(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long?,
    val texto: String,
    val arquivo: String = "",
    val criadaEm: LocalDate = LocalDate.now(),
    val dataAula: LocalDate? = null,
    @ColumnInfo(defaultValue = "''") val titulo: String = "",
)

/** Um arquivo de um anexo (nome em files/anexos) com o rótulo que você deu, ex.: "Quadro", "Minhas anotações". */
@Entity(
    tableName = "anexo_arquivo",
    foreignKeys = [ForeignKey(entity = Anotacao::class, parentColumns = ["id"], childColumns = ["anotacaoId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("anotacaoId")],
)
data class ArquivoAnexo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val anotacaoId: Long,
    val arquivo: String,
    @ColumnInfo(defaultValue = "''") val nome: String = "",
)

/** Contatos de uma matéria. Campo vazio não aparece. */
@Entity(
    tableName = "contato",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
)
data class Contato(
    @PrimaryKey val disciplinaId: Long,
    val emailProfessor: String = "",
    val atendimento: String = "",
    val monitor: String = "",
    val grupo: String = "",
)

@Dao
interface ExtrasDao {
    @Query("SELECT * FROM contato WHERE disciplinaId = :id") fun contato(id: Long): Flow<Contato?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun salvarContato(c: Contato)

    @Query("SELECT * FROM plano_matricula ORDER BY nome") fun planoMatricula(): Flow<List<PlanoMatricula>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun salvarNoPlano(p: PlanoMatricula)
    @Delete suspend fun tirarDoPlano(p: PlanoMatricula)

    @Query("SELECT * FROM atividade_complementar ORDER BY data DESC, id DESC") fun atividades(): Flow<List<AtividadeComplementar>>
    @Insert suspend fun inserirAtividade(a: AtividadeComplementar): Long
    @Update suspend fun atualizarAtividade(a: AtividadeComplementar)
    @Delete suspend fun excluirAtividade(a: AtividadeComplementar)

    @Query("SELECT * FROM anotacao WHERE disciplinaId = :id ORDER BY criadaEm DESC, id DESC") fun anotacoes(id: Long): Flow<List<Anotacao>>
    @Insert suspend fun inserirAnotacao(a: Anotacao): Long
    @Update suspend fun atualizarAnotacao(a: Anotacao)
    @Delete suspend fun excluirAnotacao(a: Anotacao)

    @Query("SELECT * FROM anotacao ORDER BY COALESCE(dataAula, criadaEm) DESC, id DESC") fun todasAnotacoes(): Flow<List<Anotacao>>
    @Query("SELECT * FROM anexo_arquivo ORDER BY id") fun arquivos(): Flow<List<ArquivoAnexo>>
    @Query("SELECT arquivo FROM anexo_arquivo UNION SELECT arquivo FROM atividade_complementar WHERE arquivo != ''")
    suspend fun nomesDeArquivos(): List<String>
    @Insert suspend fun inserirArquivos(a: List<ArquivoAnexo>)
    @Query("DELETE FROM anexo_arquivo WHERE anotacaoId = :id") suspend fun apagarArquivosDe(id: Long)

    /** Grava o anexo e troca a lista de arquivos dele numa transação. Devolve o id. */
    @Transaction
    suspend fun salvarAnexo(a: Anotacao, arquivos: List<ArquivoAnexo>): Long {
        val id = if (a.id == 0L) inserirAnotacao(a) else a.id.also { atualizarAnotacao(a) }
        apagarArquivosDe(id)
        inserirArquivos(arquivos.map { it.copy(id = 0, anotacaoId = id) })
        return id
    }
}
