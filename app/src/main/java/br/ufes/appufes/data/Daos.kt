package br.ufes.appufes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SemestreDao {
    @Query("SELECT * FROM semestre ORDER BY nome DESC")
    fun todos(): Flow<List<Semestre>>

    @Query("SELECT * FROM semestre WHERE atual = 1 LIMIT 1")
    fun atual(): Flow<Semestre?>

    @Query("SELECT * FROM semestre WHERE id = :id")
    suspend fun porId(id: Long): Semestre?

    @Query("SELECT * FROM semestre WHERE nome = :nome LIMIT 1")
    suspend fun porNome(nome: String): Semestre?

    @Insert suspend fun inserir(s: Semestre): Long
    @Update suspend fun atualizar(s: Semestre)
    @Delete suspend fun excluir(s: Semestre)

    @Query("UPDATE semestre SET atual = (id = :id)")
    suspend fun definirAtual(id: Long)

    /** Cria o semestre; o primeiro criado vira o atual. */
    @Transaction
    suspend fun criar(nome: String): Long {
        val id = inserir(Semestre(nome = nome.trim()))
        if (quantidadeAtuais() == 0) definirAtual(id)
        return id
    }

    @Query("SELECT COUNT(*) FROM semestre WHERE atual = 1")
    suspend fun quantidadeAtuais(): Int
}

@Dao
interface DisciplinaDao {
    @Query(
        "SELECT * FROM disciplina WHERE semestreId = :semestreId AND (:incluirArquivadas OR arquivada = 0) ORDER BY arquivada, nome",
    )
    fun doSemestre(semestreId: Long, incluirArquivadas: Boolean): Flow<List<Disciplina>>

    @Query("SELECT * FROM disciplina WHERE id = :id")
    suspend fun porId(id: Long): Disciplina?

    @Query("SELECT * FROM disciplina WHERE semestreId = :semestreId")
    suspend fun listaDoSemestre(semestreId: Long): List<Disciplina>

    @Query("SELECT * FROM disciplina WHERE id = :id")
    fun observar(id: Long): Flow<Disciplina?>

    @Insert suspend fun inserir(d: Disciplina): Long
    @Update suspend fun atualizar(d: Disciplina)
    @Delete suspend fun excluir(d: Disciplina)

    @Query("SELECT * FROM disciplina ORDER BY id")
    suspend fun todas(): List<Disciplina>

    @Query("SELECT * FROM disciplina")
    fun observarTodas(): Flow<List<Disciplina>>

    @Query("UPDATE disciplina SET arquivada = :arquivada WHERE id = :id")
    suspend fun definirArquivada(id: Long, arquivada: Boolean)
}

@Dao
interface AvaliacaoDao {
    @Query("SELECT * FROM avaliacao WHERE disciplinaId = :disciplinaId ORDER BY data IS NULL, data, id")
    fun daDisciplina(disciplinaId: Long): Flow<List<Avaliacao>>

    @Query("SELECT * FROM avaliacao WHERE disciplinaId = :disciplinaId")
    suspend fun listaDaDisciplina(disciplinaId: Long): List<Avaliacao>

    @Query("SELECT a.* FROM avaliacao a JOIN disciplina d ON d.id = a.disciplinaId WHERE d.semestreId = :semestreId")
    fun doSemestre(semestreId: Long): Flow<List<Avaliacao>>

    @Query("SELECT * FROM avaliacao") fun todas(): Flow<List<Avaliacao>>

    @Insert suspend fun inserir(a: Avaliacao): Long
    @Update suspend fun atualizar(a: Avaliacao)
    @Delete suspend fun excluir(a: Avaliacao)
}
