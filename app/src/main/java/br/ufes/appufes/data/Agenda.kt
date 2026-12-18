package br.ufes.appufes.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.EventosAgenda
import br.ufes.appufes.dominio.TipoAvaliacao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

/**
 * Grava as provas com data e os horários da grade numa agenda do Google que você escolhe (vale para todos os seus aparelhos).
 * Cada atualização apaga só os eventos marcados pelo app e grava de novo; o resto da agenda não é tocado.
 */
object Agenda {
    data class Calendario(val id: Long, val nome: String, val conta: String)

    private const val FORMATO = 2

    /** O que vai para a agenda (Ajustes › Google Agenda). Padrão: só provas e outras avaliações. */
    enum class TipoEvento(val rotulo: String) {
        PROVAS("Provas (inclui final e substitutiva)"), AVALIACOES("Trabalhos, listas e outras avaliações"),
        AULAS("Aulas da grade (toda semana)"), CALENDARIO("Datas do calendário acadêmico"),
    }

    fun tipos(ctx: Context): Set<TipoEvento> = prefs(ctx).getString("tipos", null)
        ?.split(',')?.mapNotNull { n -> TipoEvento.entries.firstOrNull { it.name == n } }?.toSet()
        ?: setOf(TipoEvento.PROVAS, TipoEvento.AVALIACOES)

    /** Ao mudar, a próxima atualização tira da agenda os eventos dos tipos desligados. */
    fun mudarTipos(ctx: Context, novos: Set<TipoEvento>) {
        prefs(ctx).edit().putString("tipos", novos.joinToString(",") { it.name }).apply()
        marcarMudanca(ctx)
    }
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("agenda", Context.MODE_PRIVATE)

    fun calendarioEscolhido(ctx: Context): Long? = prefs(ctx).getLong("id", -1).takeIf { it >= 0 }

    /** Tira da agenda os eventos que o app gravou (ao desligar). */
    fun limpar(ctx: Context) {
        val id = calendarioEscolhido(ctx) ?: return
        if (temPermissao(ctx)) ctx.contentResolver.delete(Events.CONTENT_URI, "${Events.CALENDAR_ID} = ? AND ${Events.DESCRIPTION} LIKE ?", arrayOf(id.toString(), "%${EventosAgenda.MARCA}%"))
    }

    fun escolher(ctx: Context, id: Long?) {
        prefs(ctx).edit().putLong("id", id ?: -1).putLong("feita", -1).apply()
    }

    fun marcarMudanca(ctx: Context) {
        val p = prefs(ctx)
        p.edit().putLong("geracao", p.getLong("geracao", 0) + 1).apply()
    }

    fun temPermissao(ctx: Context) = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        .all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun calendarios(ctx: Context): List<Calendario> {
        if (!temPermissao(ctx)) return emptyList()
        val lista = mutableListOf<Calendario>()
        ctx.contentResolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME),
            "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1",
            arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), Calendars.CALENDAR_DISPLAY_NAME,
        )?.use { c -> while (c.moveToNext()) lista += Calendario(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "") }
        return lista
    }

    suspend fun atualizarSePreciso(ctx: Context, banco: BancoApp) {
        val p = prefs(ctx)
        // FORMATO muda quando o que vai para a agenda muda: força regravar (v2: aulas deixaram de ir por padrão).
        if (calendarioEscolhido(ctx) == null || !temPermissao(ctx) ||
            (p.getLong("geracao", 0) == p.getLong("feita", -1) && p.getInt("formato", 1) == FORMATO)) return
        atualizar(ctx, banco)
    }

    /** Devolve quantos eventos gravou. */
    suspend fun atualizar(ctx: Context, banco: BancoApp): Int = trava.withLock { atualizarSemTrava(ctx, banco) }

    /** Duas atualizações ao mesmo tempo apagariam e inseririam em dobro. */
    private val trava = Mutex()

    private suspend fun atualizarSemTrava(ctx: Context, banco: BancoApp): Int {
        val id = calendarioEscolhido(ctx) ?: return 0
        if (!temPermissao(ctx)) return 0
        val geracao = prefs(ctx).getLong("geracao", 0)
        val zona = ZoneId.systemDefault()
        val eventos = mutableListOf<EventosAgenda.Evento>()
        val tipos = tipos(ctx)
        val provas = setOf(TipoAvaliacao.PROVA, TipoAvaliacao.PROVA_FINAL, TipoAvaliacao.SUBSTITUTIVA)
        banco.semestres().atual().first()?.let { s ->
            val feriados = banco.frequencia().listaFeriados().map { it.inicio to it.fim }
            for (d in banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada }) {
                banco.avaliacoes().listaDaDisciplina(d.id).forEach { a ->
                    val tipo = if (a.tipo in provas) TipoEvento.PROVAS else TipoEvento.AVALIACOES
                    if (a.data != null && tipo in tipos) eventos += EventosAgenda.prova(EventosAgenda.Prova(d.nome, a.nome, a.tipo.rotulo, a.data, a.observacoes), zona)
                }
                if (TipoEvento.AULAS in tipos) banco.frequencia().listaHorarios(d.id).forEach { h ->
                    EventosAgenda.aula(EventosAgenda.Aula(d.nome, h.diaSemana, h.inicio, h.fim, h.sala, h.vigenciaInicio, h.vigenciaFim), feriados, zona)?.let { eventos += it }
                }
            }
        }
        if (TipoEvento.CALENDARIO in tipos) {
            val hoje = java.time.LocalDate.now()
            CalendarioUfes.eventos.filter { it.fim >= hoje }.forEach { eventos += EventosAgenda.academico(it) }
        }
        val cr = ctx.contentResolver
        cr.delete(Events.CONTENT_URI, "${Events.CALENDAR_ID} = ? AND ${Events.DESCRIPTION} LIKE ?", arrayOf(id.toString(), "%${EventosAgenda.MARCA}%"))
        for (e in eventos) {
            val v = ContentValues().apply {
                put(Events.CALENDAR_ID, id)
                put(Events.TITLE, e.titulo)
                put(Events.DESCRIPTION, e.descricao)
                put(Events.EVENT_LOCATION, e.local)
                put(Events.DTSTART, e.inicioMs)
                put(Events.EVENT_TIMEZONE, e.fuso)
                put(Events.ALL_DAY, if (e.diaInteiro) 1 else 0)
                e.fimMs?.let { put(Events.DTEND, it) }
                e.duracao?.let { put(Events.DURATION, it) }
                e.regra?.let { put(Events.RRULE, it) }
                e.excecoes?.let { put(Events.EXDATE, it) }
                put(Events.HAS_ALARM, if (e.avisos.isEmpty()) 0 else 1)
            }
            val uri = cr.insert(Events.CONTENT_URI, v) ?: continue
            val evento = uri.lastPathSegment?.toLongOrNull() ?: continue
            e.avisos.forEach { min ->
                cr.insert(Reminders.CONTENT_URI, ContentValues().apply {
                    put(Reminders.EVENT_ID, evento)
                    put(Reminders.MINUTES, min)
                    put(Reminders.METHOD, Reminders.METHOD_ALERT)
                })
            }
        }
        prefs(ctx).edit().putLong("feita", geracao).putInt("formato", FORMATO).apply()
        return eventos.size
    }
}
