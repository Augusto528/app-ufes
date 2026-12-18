package br.ufes.appufes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import br.ufes.appufes.dominio.CalculoCategoria
import br.ufes.appufes.dominio.CategoriaNotas
import br.ufes.appufes.dominio.ConfigNotas
import br.ufes.appufes.dominio.DestinoExtra
import br.ufes.appufes.dominio.PontoExtra
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

/** Grupo de avaliações da matéria (ex.: Provas peso 3, Testes peso 1). */
@Entity(
    tableName = "categoria",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("disciplinaId")],
)
data class Categoria(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long,
    val nome: String,
    val peso: BigDecimal = BigDecimal.ONE,
    val calculo: CalculoCategoria = CalculoCategoria.SOMA,
    val descartarMenor: Boolean = false,
)

/** Ponto extra; [alvoId] = categoria ou avaliação do [destino], nulo para a média final. */
@Entity(
    tableName = "ponto_extra",
    foreignKeys = [ForeignKey(entity = Disciplina::class, parentColumns = ["id"], childColumns = ["disciplinaId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("disciplinaId")],
)
data class PontoExtraSalvo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val disciplinaId: Long,
    val descricao: String,
    val pontos: BigDecimal,
    val destino: DestinoExtra = DestinoExtra.MEDIA,
    val alvoId: Long? = null,
)

@Dao
interface CategoriaDao {
    @Query("SELECT * FROM categoria WHERE disciplinaId = :id ORDER BY id") fun daDisciplina(id: Long): Flow<List<Categoria>>
    @Query("SELECT c.* FROM categoria c JOIN disciplina d ON d.id = c.disciplinaId WHERE d.semestreId = :semestreId") fun doSemestre(semestreId: Long): Flow<List<Categoria>>
    @Query("SELECT * FROM categoria WHERE disciplinaId = :id") suspend fun listaDaDisciplina(id: Long): List<Categoria>
    @Insert suspend fun inserir(c: Categoria): Long
    @Update suspend fun atualizar(c: Categoria)
    @Delete suspend fun apagar(c: Categoria)
    @Query("UPDATE avaliacao SET categoriaId = NULL WHERE categoriaId = :id") suspend fun soltarAvaliacoes(id: Long)
    @Query("DELETE FROM ponto_extra WHERE destino = 'CATEGORIA' AND alvoId = :id") suspend fun apagarExtrasDaCategoria(id: Long)

    /** As avaliações da categoria ficam sem categoria (voltam a contar sozinhas); os pontos extras dela somem. */
    @Transaction suspend fun excluir(c: Categoria) { soltarAvaliacoes(c.id); apagarExtrasDaCategoria(c.id); apagar(c) }

    @Query("SELECT * FROM ponto_extra WHERE disciplinaId = :id ORDER BY id") fun extras(id: Long): Flow<List<PontoExtraSalvo>>
    @Query("SELECT p.* FROM ponto_extra p JOIN disciplina d ON d.id = p.disciplinaId WHERE d.semestreId = :semestreId") fun extrasDoSemestre(semestreId: Long): Flow<List<PontoExtraSalvo>>
    @Query("SELECT * FROM ponto_extra WHERE disciplinaId = :id") suspend fun listaExtras(id: Long): List<PontoExtraSalvo>
    @Insert suspend fun inserirExtra(p: PontoExtraSalvo): Long
    @Update suspend fun atualizarExtra(p: PontoExtraSalvo)
    @Delete suspend fun excluirExtra(p: PontoExtraSalvo)
    @Query("DELETE FROM ponto_extra WHERE destino = 'AVALIACAO' AND alvoId = :avaliacaoId") suspend fun apagarExtrasDaAvaliacao(avaliacaoId: Long)
}

/** Monta o que o MotorNotas precisa a partir do banco. */
fun configNotas(d: Disciplina, categorias: List<Categoria>, extras: List<PontoExtraSalvo>) = ConfigNotas(
    categorias = categorias.filter { it.disciplinaId == d.id }.map { CategoriaNotas(it.id, it.peso, it.calculo, it.descartarMenor) },
    extras = extras.filter { it.disciplinaId == d.id }.map { PontoExtra(it.pontos, it.destino, it.alvoId) },
    limitarAvaliacao = d.limitarAvaliacao, limitarCategoria = d.limitarCategoria, limitarMedia = d.limitarMedia,
)
