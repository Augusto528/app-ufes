package br.ufes.appufes.desktop

import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.dominio.StatusAvaliacao
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.AgendaEstudo
import br.ufes.appufes.dominio.MotorNotas
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Agenda de estudo no PC: mesma regra do celular (DadosEstudo), com as preferências em java.util.prefs. */
object EstudoPc {
    private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/estudo")
    fun horasPorDia() = prefs.getInt("horas_dia", 3)
    fun mudarHorasPorDia(h: Int) = prefs.putInt("horas_dia", h)
    fun avisos() = prefs.getBoolean("avisos", true)
    fun mudarAvisos(v: Boolean) = prefs.putBoolean("avisos", v)

    suspend fun alvos(banco: BancoPc): List<AgendaEstudo.Alvo> {
        val s = banco.semestres().atual().first() ?: return emptyList()
        return banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada && it.situacao == SituacaoDisciplina.CURSANDO }.flatMap { d ->
            val avs = banco.avaliacoes().listaDaDisciplina(d.id)
            val cfg = configNotas(d, banco.categorias().listaDaDisciplina(d.id), banco.categorias().listaExtras(d.id))
            val r = MotorNotas.calcular(avs.map { it.item() }, d.regra, config = cfg)
            val dif = AgendaEstudo.dificuldade(r.notaNecessariaNaFinal ?: r.necessariaNasRestantes)
            avs.filter { it.nota == null && it.status == StatusAvaliacao.PENDENTE }.mapNotNull { a -> a.data?.let { AgendaEstudo.Alvo(d.nome, a.nome, a.tipo, it, dif) } }
        }
    }

    suspend fun plano(banco: BancoPc, hoje: LocalDate = LocalDate.now()) = AgendaEstudo.montar(hoje, alvos(banco), horasPorDia())
}
