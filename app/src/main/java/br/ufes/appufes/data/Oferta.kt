package br.ufes.appufes.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import br.ufes.appufes.dominio.LeitorOferta
import br.ufes.appufes.dominio.Planejador
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Oferta importada de um semestre (do PDF "Relatório Oferta"), guardada como JSON, e as turmas que você escolheu
 * no montador de horário ("CÓDIGO|turma" separados por ";").
 */
@Entity(tableName = "oferta")
data class OfertaSalva(
    @PrimaryKey val semestre: String, val dados: String, val escolhas: String = "",
    /** Segunda montagem, para comparar com a primeira. [usandoB]: qual delas está na tela. */
    @ColumnInfo(defaultValue = "''") val escolhasB: String = "",
    @ColumnInfo(defaultValue = "0") val usandoB: Boolean = false,
) {
    val oferta: LeitorOferta.Oferta get() = Oferta.ler(semestre, dados)
    val turmasEscolhidas: Map<String, String> get() = turmas(usandoB)
    fun turmas(b: Boolean): Map<String, String> = (if (b) escolhasB else escolhas).split(';').filter { '|' in it }.associate { it.substringBefore('|') to it.substringAfter('|') }
    fun comEscolhas(m: Map<String, String>) = if (usandoB) copy(escolhasB = Oferta.escolhas(m)) else copy(escolhas = Oferta.escolhas(m))
}

@Dao
interface OfertaDao {
    @Query("SELECT * FROM oferta ORDER BY semestre DESC LIMIT 1") fun ultima(): Flow<OfertaSalva?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun salvar(o: OfertaSalva)
}

object Oferta {
    /** Substitui a oferta do mesmo semestre, mantendo as turmas escolhidas que ainda existem. */
    suspend fun salvar(dao: OfertaDao, o: LeitorOferta.Oferta, anterior: OfertaSalva?) {
        val semestre = o.semestre ?: anterior?.semestre ?: "próximo"
        val mesmo = anterior?.takeIf { it.semestre == semestre }
        fun validas(b: Boolean) = mesmo?.turmas(b).orEmpty()
            .filter { (cod, t) -> o.disciplinas.any { d -> d.codigo == cod && d.turmas.any { it.turma == t } } }
        dao.salvar(OfertaSalva(semestre, Oferta.escrever(o), Oferta.escolhas(validas(false)), Oferta.escolhas(validas(true)), mesmo?.usandoB ?: false))
    }

    fun escrever(o: LeitorOferta.Oferta): String = JSONArray(o.disciplinas.map { d ->
        JSONObject().put("codigo", d.codigo).put("nome", d.nome).put("periodo", d.periodo ?: JSONObject.NULL).put("ch", d.cargaHoraria)
            .put("turmas", JSONArray(d.turmas.map { t ->
                JSONObject().put("turma", t.turma).put("ofertadas", t.ofertadas).put("ocupadas", t.ocupadas).put("disponiveis", t.disponiveis)
                    .put("docente", t.docente).put("horarios", Planejador.escrever(t.blocos))
            }))
    }).toString()

    fun ler(semestre: String, json: String): LeitorOferta.Oferta {
        val a = JSONArray(json)
        return LeitorOferta.Oferta(semestre, (0 until a.length()).map { a.getJSONObject(it) }.map { d ->
            val ts = d.getJSONArray("turmas")
            LeitorOferta.Disciplina(
                d.getString("codigo"), d.getString("nome"), if (d.isNull("periodo")) null else d.getInt("periodo"), d.getInt("ch"),
                (0 until ts.length()).map { ts.getJSONObject(it) }.map { t ->
                    LeitorOferta.Turma(t.getString("turma"), t.getString("ofertadas"), t.getInt("ocupadas"), t.getInt("disponiveis"),
                        t.getString("docente"), Planejador.ler(t.getString("horarios")) ?: emptyList())
                },
            )
        })
    }

    fun escolhas(m: Map<String, String>) = m.entries.joinToString(";") { "${it.key}|${it.value}" }
}
