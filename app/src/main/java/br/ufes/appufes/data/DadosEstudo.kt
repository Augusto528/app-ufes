package br.ufes.appufes.data

import android.content.Context
import br.ufes.appufes.dominio.AgendaEstudo
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.StatusAvaliacao
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Liga a agenda de estudo automática ao banco: avaliações com data e sem nota do semestre atual. */
object DadosEstudo {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("estudo", Context.MODE_PRIVATE)
    fun horasPorDia(ctx: Context) = prefs(ctx).getInt("horas_dia", 3)
    fun mudarHorasPorDia(ctx: Context, h: Int) { prefs(ctx).edit().putInt("horas_dia", h).apply() }
    fun avisos(ctx: Context) = prefs(ctx).getBoolean("avisos", true)
    fun mudarAvisos(ctx: Context, v: Boolean) { prefs(ctx).edit().putBoolean("avisos", v).apply() }

    suspend fun alvos(banco: BancoApp): List<AgendaEstudo.Alvo> {
        val s = banco.semestres().atual().first() ?: return emptyList()
        return banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada && it.situacao == SituacaoDisciplina.CURSANDO }.flatMap { d ->
            val avs = banco.avaliacoes().listaDaDisciplina(d.id)
            val cfg = configNotas(d, banco.categorias().listaDaDisciplina(d.id), banco.categorias().listaExtras(d.id))
            val r = MotorNotas.calcular(avs.map { it.item() }, d.regra, config = cfg)
            val dif = AgendaEstudo.dificuldade(r.notaNecessariaNaFinal ?: r.necessariaNasRestantes)
            avs.filter { it.nota == null && it.status == StatusAvaliacao.PENDENTE }.mapNotNull { a ->
                a.data?.let { AgendaEstudo.Alvo(d.nome, a.nome, a.tipo, it, dif) }
            }
        }
    }

    suspend fun plano(ctx: Context, banco: BancoApp, hoje: LocalDate = LocalDate.now()) = AgendaEstudo.montar(hoje, alvos(banco), horasPorDia(ctx))
}
