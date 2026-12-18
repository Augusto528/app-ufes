package br.ufes.appufes.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Matéria da matriz que você já concluiu antes de usar o app (pelo nome da matriz). Aprovadas no app contam sozinhas. */
@Entity(tableName = "concluida")
data class Concluida(@PrimaryKey val nome: String)

@Dao
interface HistoricoDao {
    @Query("SELECT nome FROM concluida")
    fun concluidas(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun marcar(c: Concluida)

    @Query("DELETE FROM concluida WHERE nome = :nome")
    suspend fun desmarcar(nome: String)
}
