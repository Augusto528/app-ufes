package br.ufes.appufes.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import br.ufes.appufes.dominio.Professores
import kotlinx.coroutines.flow.Flow

/** Contato de um professor. Não depende das matérias: continua aqui quando o semestre acaba ou a matéria é excluída. */
@Entity(tableName = "professor")
data class Professor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val email: String = "",
    /** Outro e-mail (pessoal ou institucional). */
    val email2: String = "",
    /** Vazio: o app usa o das matérias (ver Professores.Ficha). */
    val departamento: String = "",
    /** Nomes das matérias, um por linha. */
    val materias: String = "",
    val observacoes: String = "",
    /** Sugestão que você dispensou: não aparece na lista, só não é oferecida de novo. */
    @ColumnInfo(defaultValue = "0") val ignorado: Boolean = false,
) {
    val listaMaterias: List<String> get() = materias.split('\n').filter { it.isNotBlank() }
    val emails: List<String> get() = listOf(email, email2).filter(Professores::emailValido)
}

@Dao
interface ProfessorDao {
    /** Todos, inclusive os ignorados. */
    @Query("SELECT * FROM professor") fun todos(): Flow<List<Professor>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun gravar(p: Professor): Long
    @Delete suspend fun excluir(p: Professor)

    @Query("SELECT * FROM contato") fun contatos(): Flow<List<Contato>>
    @Query("SELECT * FROM contato WHERE disciplinaId = :id") suspend fun contato(id: Long): Contato?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun gravarContato(c: Contato)

    /** Grava o professor e leva o e-mail dele para as [materias] que ainda não têm o do professor (Contatos, na tela da matéria). */
    @Transaction
    suspend fun salvar(p: Professor, materias: List<Long>) {
        gravar(p)
        if (Professores.emailValido(p.email)) for (id in materias) {
            val c = contato(id) ?: Contato(id)
            if (c.emailProfessor.isBlank()) gravarContato(c.copy(emailProfessor = p.email))
        }
    }
}
