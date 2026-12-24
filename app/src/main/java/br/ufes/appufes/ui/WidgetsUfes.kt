package br.ufes.appufes.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import br.ufes.appufes.AppUfes
import br.ufes.appufes.MainActivity
import br.ufes.appufes.R
import br.ufes.appufes.dominio.LinksUfes
import br.ufes.appufes.dominio.Widgets
import br.ufes.appufes.ui.telas.DadosWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class WidgetAulasHoje : WidgetUfes(TipoWidget.HOJE)
class WidgetProximas : WidgetUfes(TipoWidget.PROXIMAS)
class WidgetFaltas : WidgetUfes(TipoWidget.FALTAS)
class WidgetNotas : WidgetUfes(TipoWidget.NOTAS)
class WidgetPassarDireto : WidgetUfes(TipoWidget.PASSAR)
class WidgetGrade : WidgetUfes(TipoWidget.GRADE)
class WidgetLancarNota : WidgetUfes(TipoWidget.LANCAR)
class WidgetSites : WidgetUfes(TipoWidget.SITES)
class WidgetCalendarioFaltas : WidgetUfes(TipoWidget.MES_FALTAS)
class WidgetCalendarioUfes : WidgetUfes(TipoWidget.MES_UFES)

/** [atalho]: a tela do app que o toque abre (ver [destinoDoAtalho]). */
enum class TipoWidget(val classe: Class<out WidgetUfes>, val titulo: Int, val icone: String, val cor: Int, val atalho: String) {
    HOJE(WidgetAulasHoje::class.java, R.string.wg_hoje, "◷", 0xFF2AD4FF.toInt(), Destino.FALTAS.rota),
    PROXIMAS(WidgetProximas::class.java, R.string.wg_prox, "▦", 0xFF8B7BFF.toInt(), Destino.MATERIAS.rota),
    FALTAS(WidgetFaltas::class.java, R.string.wg_faltas, "✓", Widgets.AMARELO, Destino.FALTAS.rota),
    NOTAS(WidgetNotas::class.java, R.string.wg_notas, "▮", Widgets.VERDE, Destino.DESEMPENHO.rota),
    PASSAR(WidgetPassarDireto::class.java, R.string.wg_passar, "✦", 0xFFB6F03C.toInt(), Destino.MATERIAS.rota),
    GRADE(WidgetGrade::class.java, R.string.wg_grade, "▦", 0xFFB388FF.toInt(), Destino.FALTAS.rota),
    LANCAR(WidgetLancarNota::class.java, R.string.wg_nota, "✎", 0xFF2FD46B.toInt(), LANCAR_NOTAS),
    SITES(WidgetSites::class.java, R.string.wg_sites, "↗", 0xFF4FC3F7.toInt(), Destino.LINKS.rota),
    MES_FALTAS(WidgetCalendarioFaltas::class.java, R.string.wg_fcal, "▦", 0xFFFF4D6A.toInt(), Destino.FALTAS.rota),
    MES_UFES(WidgetCalendarioUfes::class.java, R.string.wg_ucal, "▦", 0xFF2AD4FF.toInt(), Destino.CALENDARIOS.rota),
}

const val LANCAR_NOTAS = "lancar"
private val MATERIA = Regex("materia/\\d+")

/** A rota do app para um atalho de widget; nulo se não for uma tela conhecida (o Intent pode vir de fora). */
fun destinoDoAtalho(atalho: String): String? = atalho.takeIf { a -> a == LANCAR_NOTAS || MATERIA.matches(a) || Destino.entries.any { it.rota == a } }

/** Widgets da tela inicial, um por assunto. O que cada um mostra vem de [Widgets] (núcleo), igual no PC. */
abstract class WidgetUfes(private val tipo: TipoWidget) : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, g: AppWidgetManager, ids: IntArray) = emSegundoPlano { atualizar(ctx, g, mapOf(tipo to ids)) }

    override fun onAppWidgetOptionsChanged(ctx: Context, g: AppWidgetManager, id: Int, opcoes: Bundle) = onUpdate(ctx, g, intArrayOf(id))

    override fun onDeleted(ctx: Context, ids: IntArray) = MesDoWidget.esquecer(ctx, ids)

    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            MUDAR_MES -> {
                val id = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
                MesDoWidget.guardar(ctx, id, i.getStringExtra(MES)?.let(YearMonth::parse), LocalDate.now())
                onUpdate(ctx, AppWidgetManager.getInstance(ctx), intArrayOf(id))
            }
            FALTEI_HOJE -> emSegundoPlano {
                // O botão vale só para o dia em que foi desenhado: depois da meia-noite, o toque apenas atualiza o widget.
                val hoje = LocalDate.now()
                if (i.getStringExtra(DIA) == "$hoje") leitor(ctx).faltarHoje(hoje, i.getBooleanExtra(FALTEI, true))
                atualizarTodos(ctx)
                WidgetResumo.atualizarTodos(ctx)
            }
            else -> super.onReceive(ctx, i)
        }
    }

    private fun emSegundoPlano(fazer: suspend () -> Unit) {
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch { try { fazer() } finally { pendente?.finish() } }
    }

    companion object {
        const val MUDAR_MES = "br.ufes.appufes.widget.MUDAR_MES"
        const val FALTEI_HOJE = "br.ufes.appufes.widget.FALTEI_HOJE"
        const val MES = "mes"
        const val DIA = "dia"
        const val FALTEI = "faltei"

        private fun leitor(ctx: Context) = (ctx.applicationContext as AppUfes).banco.let { DadosWidgets(it.semestres(), it.disciplinas(), it.avaliacoes(), it.categorias(), it.frequencia()) }

        /** Chamado quando você sai do app, para os widgets refletirem o que mudou. */
        suspend fun atualizarTodos(ctx: Context) {
            val g = AppWidgetManager.getInstance(ctx)
            atualizar(ctx, g, TipoWidget.entries.associateWith { g.getAppWidgetIds(ComponentName(ctx, it.classe)) })
        }

        private suspend fun atualizar(ctx: Context, g: AppWidgetManager, ids: Map<TipoWidget, IntArray>) {
            if (ids.values.all { it.isEmpty() }) return
            val agora = LocalDateTime.now()
            val dados = runCatching { leitor(ctx).ler(agora) }.getOrNull()
            ids.forEach { (tipo, lista) -> lista.forEach { id -> g.updateAppWidget(id, WidgetVistas(ctx, tipo, id, agora).montar(dados, g.getAppWidgetOptions(id))) } }
        }
    }
}

/** O mês que cada calendário mostra. Vale só no dia em que você mudou: no dia seguinte ele volta ao mês atual. */
object MesDoWidget {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("widgets_mes", Context.MODE_PRIVATE)
    fun ler(ctx: Context, id: Int, hoje: LocalDate): YearMonth =
        prefs(ctx).getString("$id", null)?.split('|')?.takeIf { it.size == 2 && it[1] == "$hoje" }?.let { YearMonth.parse(it[0]) } ?: YearMonth.from(hoje)
    fun guardar(ctx: Context, id: Int, mes: YearMonth?, hoje: LocalDate) = prefs(ctx).edit().putString("$id", mes?.let { "$it|$hoje" }).apply()
    fun esquecer(ctx: Context, ids: IntArray) = prefs(ctx).edit().apply { ids.forEach { remove("$it") } }.apply()
}

/** Monta a aparência de um widget. */
class WidgetVistas(private val ctx: Context, private val tipo: TipoWidget, private val id: Int, private val agora: LocalDateTime) {
    private val hoje = agora.toLocalDate()

    private fun vista(layout: Int) = RemoteViews(ctx.packageName, layout)

    fun montar(d: Widgets.Dados?, opcoes: Bundle = Bundle.EMPTY): RemoteViews {
        val largura = opcoes.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 340
        val altura = opcoes.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: if (tipo == TipoWidget.GRADE) 260 else 380
        val v = when (tipo) {
            TipoWidget.NOTAS -> notas(d)
            TipoWidget.GRADE -> grade(d, largura, altura)
            TipoWidget.MES_FALTAS -> mesFaltas(d, largura, altura)
            TipoWidget.MES_UFES -> mesUfes(largura, altura)
            TipoWidget.SITES -> lista { sites(it) }
            else -> lista { v ->
                when {
                    d == null -> vazio(v, "Abra o app para atualizar.")
                    d.semestre == null -> vazio(v, "Crie um semestre no app e marque-o como atual.")
                    tipo == TipoWidget.HOJE -> aulasDeHoje(v, d)
                    tipo == TipoWidget.PROXIMAS -> proximas(v, d)
                    tipo == TipoWidget.FALTAS -> faltas(v, d)
                    tipo == TipoWidget.PASSAR -> passar(v, d)
                    else -> lancar(v, d)
                }
            }
        }
        v.setOnClickPendingIntent(android.R.id.background, abrir(tipo.atalho))
        return v
    }

    // ---------- peças ----------

    /** Abre o app na tela do [atalho]. O endereço só serve para o Android não misturar os cliques de um widget com os de outro. */
    private fun abrir(atalho: String): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setData(Uri.parse("appufes://widget/$atalho")).putExtra(WidgetResumo.ATALHO, atalho)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun avisar(acao: String, endereco: String, extras: Intent.() -> Unit): PendingIntent {
        val i = Intent(ctx, tipo.classe).setAction(acao).setData(Uri.parse("appufes://widget/$id/$endereco")).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).apply(extras)
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun cabecalho(v: RemoteViews, titulo: String = ctx.getString(tipo.titulo)) {
        v.setTextViewText(R.id.wg_ico, tipo.icone)
        v.setTextColor(R.id.wg_ico, tipo.cor)
        v.setTextViewText(R.id.wg_titulo, titulo)
    }

    private fun lista(preencher: (RemoteViews) -> Unit): RemoteViews = vista(R.layout.wg_lista).also { cabecalho(it); it.removeAllViews(R.id.wg_itens); preencher(it) }

    private fun vazio(v: RemoteViews, texto: String) {
        v.setViewVisibility(R.id.wg_vazio, View.VISIBLE)
        v.setTextViewText(R.id.wg_vazio, texto)
    }

    private fun linha(cor: Int, titulo: String, texto: String, quadro: Pair<String, String>? = null, chip: String? = null, corChip: Int = Widgets.TEXTO, corTexto: Int = Widgets.APAGADO) =
        vista(R.layout.wg_linha).apply {
            if (quadro == null) setViewVisibility(R.id.wg_cal, View.GONE)
            else { setTextViewText(R.id.wg_c1, quadro.first); setTextViewText(R.id.wg_c2, quadro.second) }
            setInt(R.id.wg_cor, "setBackgroundColor", cor)
            setTextViewText(R.id.wg_l1, titulo)
            setTextViewText(R.id.wg_l2, texto)
            setTextColor(R.id.wg_l2, corTexto)
            if (chip == null) setViewVisibility(R.id.wg_dir, View.GONE)
            else { setTextViewText(R.id.wg_dir, chip); setTextColor(R.id.wg_dir, corChip) }
        }

    // ---------- widgets de lista ----------

    private fun aulasDeHoje(v: RemoteViews, d: Widgets.Dados) {
        val r = Widgets.aulasDoDia(d.aulas, d.feriados, agora)
        cabecalho(v, r.titulo)
        v.setTextViewText(R.id.wg_lado, r.dia)
        r.vazio?.let { vazio(v, it) }
        r.linhas.forEach { l ->
            val a = l.aula
            val horas = "${a.inicio}" to "${a.fim}"
            v.addView(R.id.wg_itens, when (l.estado) {
                Widgets.EstadoLinha.PASSOU -> linha(0xFF3A3A44.toInt(), a.materia.nome, a.sala, horas, "✓", Widgets.APAGADO)
                Widgets.EstadoLinha.AGORA -> linha(a.materia.cor, a.materia.nome, "termina em ${l.falta}" + if (a.sala.isBlank()) "" else " · ${a.sala}", horas, "agora", Widgets.VERDE)
                Widgets.EstadoLinha.DEPOIS -> linha(a.materia.cor, a.materia.nome, a.sala, horas, l.falta?.let { "em $it" }, tipo.cor)
            })
        }
    }

    private fun proximas(v: RemoteViews, d: Widgets.Dados) {
        val l = Widgets.proximas(d.semNota, hoje).take(6)
        if (l.isEmpty()) return vazio(v, "Nada marcado daqui para frente. ✨")
        v.setTextViewText(R.id.wg_lado, if (l.size == 1) "1 próxima" else "${l.size} próximas")
        l.forEach { p ->
            val dia = p.data!!
            v.addView(R.id.wg_itens, linha(p.materia.cor, p.nome, p.materia.nome, "${dia.dayOfMonth}" to Widgets.mesCurto(dia).uppercase(), Widgets.quando(hoje, dia), Widgets.tomDoPrazo(hoje, dia).cor))
        }
    }

    private fun faltas(v: RemoteViews, d: Widgets.Dados) {
        v.setTextViewText(R.id.wg_lado, "mín. 75%")
        if (d.faltas.isEmpty()) return vazio(v, "Coloque a carga horária das matérias para ver o limite.")
        d.faltas.forEach { f ->
            v.addView(R.id.wg_itens, vista(R.layout.wg_falta).apply {
                setTextColor(R.id.wg_dot, f.materia.cor)
                setTextViewText(R.id.wg_l1, f.materia.nome)
                setTextViewText(R.id.wg_dir, f.texto)
                setProgressBar(R.id.wg_barra, 1000, (f.horas * 1000 / f.limite).coerceAtMost(1000), false)
                setInt(R.id.wg_barra, "setSecondaryProgress", ((f.horas + f.incertas) * 1000 / f.limite).coerceAtMost(1000))
                if (Build.VERSION.SDK_INT >= 31) setColorStateList(R.id.wg_barra, "setProgressTintList", ColorStateList.valueOf(f.tom.cor))
            })
        }
    }

    private fun passar(v: RemoteViews, d: Widgets.Dados) {
        if (d.passar.isEmpty()) return vazio(v, "Cadastre as matérias do semestre no app.")
        v.setTextViewText(R.id.wg_lado, "meta ${Widgets.decimal(d.passar.first().meta, 1)}")
        d.passar.forEach { p ->
            val primeira = p.minimos.firstOrNull()
            v.addView(R.id.wg_itens, if (primeira == null) linha(p.materia.cor, p.materia.nome, p.texto, corTexto = if (p.tom == Widgets.Tom.NEUTRO) Widgets.APAGADO else p.tom.cor)
            else linha(
                p.materia.cor, p.materia.nome, p.minimos.joinToString(" · ") { "${it.nome} ${Widgets.decimal(it.precisa, 1)}/${it.maximaTexto}" },
                Widgets.decimal(primeira.precisa, 1) to primeira.nome.take(6), "${p.porcento}%", p.tom.cor,
            ))
        }
    }

    private fun lancar(v: RemoteViews, d: Widgets.Dados) {
        val grupos = Widgets.aLancar(d.semNota, hoje)
        if (grupos.isEmpty()) return vazio(v, Widgets.nadaALancar(d.semNota, hoje))
        v.setTextViewText(R.id.wg_lado, "${grupos.sumOf { it.provas.size }} sem nota")
        grupos.take(4).forEach { g ->
            val nomes = g.provas.take(3).joinToString(" · ") { it.nome } + if (g.provas.size > 3) "  +${g.provas.size - 3}" else ""
            v.addView(R.id.wg_itens, linha(g.materia.cor, g.materia.nome, nomes, chip = "${g.provas.size}", corChip = g.materia.cor).apply { setOnClickPendingIntent(R.id.wg_linha, abrir("materia/${g.materia.id}")) })
        }
        val resto = grupos.size - 4
        if (resto > 0) v.addView(R.id.wg_itens, linha(0, "e mais $resto " + if (resto == 1) "matéria" else "matérias", "toque para ver todas"))
    }

    private fun sites(v: RemoteViews) {
        val l = LinksUfes.todos
        if (l.size > 8) v.setTextViewText(R.id.wg_lado, "8 de ${l.size}")
        l.take(8).forEachIndexed { i, s ->
            val endereco = Widgets.hospedeiro(s.url)
            val abrirSite = PendingIntent.getActivity(ctx, i, Intent(Intent.ACTION_VIEW, Uri.parse(s.url)), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            v.addView(R.id.wg_itens, linha(Widgets.corDoSite(endereco), s.nome, endereco, chip = "↗", corChip = Widgets.APAGADO).apply { setOnClickPendingIntent(R.id.wg_linha, abrirSite) })
        }
    }

    // ---------- notas ----------

    private fun notas(d: Widgets.Dados?): RemoteViews = vista(R.layout.wg_notas).apply {
        val n = d?.notas
        setTextViewText(R.id.wg_lado, d?.semestre.orEmpty() + if (n?.parcial == true) " · parcial" else "")
        // CR sem arredondar, como no histórico da UFES.
        setTextViewText(R.id.wg_cra, Widgets.decimal(n?.crAcumulado, 2, java.math.RoundingMode.DOWN))
        setTextViewText(R.id.wg_cr, Widgets.decimal(n?.crSemestre, 2, java.math.RoundingMode.DOWN))
        setTextViewText(R.id.wg_med, Widgets.decimal(n?.media, 2))
        setTextViewText(R.id.wg_prox, if (d == null) "Abra o app para atualizar." else
            Widgets.proximas(d.semNota, hoje).firstOrNull()?.let { "Próxima: ${it.nome} · ${it.materia.nome} · ${Widgets.quando(hoje, it.data!!)}" } ?: "Nenhuma avaliação marcada ✨")
    }

    // ---------- imagens ----------

    /** Pixels por dp da imagem; o limite evita imagens grandes demais para o Android passar à tela inicial. */
    private val escala = ctx.resources.displayMetrics.density.coerceAtMost(2.5f)

    private fun grade(d: Widgets.Dados?, largura: Int, altura: Int): RemoteViews = vista(R.layout.wg_grade).apply {
        cabecalho(this)
        val g = d?.let { Widgets.grade(it.horarios) }
        if (g == null) {
            setViewVisibility(R.id.wg_img, View.GONE)
            vazio(this, if (d == null) "Abra o app para atualizar." else "Nenhuma aula no horário. Importe o PDF de horário no app.")
            return@apply
        }
        setTextViewText(R.id.wg_lado, Widgets.ladoDaGrade(d.horarios, agora) ?: if (d.horarios.size == 1) "1 aula na semana" else "${d.horarios.size} aulas na semana")
        setImageViewBitmap(R.id.wg_img, WidgetDesenhos.grade(d.horarios, g, agora, (largura - 28).coerceIn(200, 900), (altura - 58).coerceIn(100, 900), escala))
        setContentDescription(R.id.wg_img, d.horarios.joinToString("; ", "Grade da semana: ") { "${it.materia.nome}, dia ${it.dia.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.forLanguageTag("pt-BR"))}, ${it.inicio}" })
    }

    private fun mes(largura: Int, livre: Int, desenhar: (YearMonth, Int, Int) -> android.graphics.Bitmap): RemoteViews = vista(R.layout.wg_mes).apply {
        val mes = MesDoWidget.ler(ctx, id, hoje)
        cabecalho(this)
        setTextViewText(R.id.wg_mes, if (largura < 300) Widgets.mesCurto(mes.atDay(1)).replaceFirstChar { it.uppercase() } + " ${mes.year}" else Widgets.nomeDoMes(mes))
        setOnClickPendingIntent(R.id.wg_antes, avisar(WidgetUfes.MUDAR_MES, "antes") { putExtra(WidgetUfes.MES, "${mes.minusMonths(1)}") })
        setOnClickPendingIntent(R.id.wg_agora, avisar(WidgetUfes.MUDAR_MES, "hoje") {})
        setOnClickPendingIntent(R.id.wg_depois, avisar(WidgetUfes.MUDAR_MES, "depois") { putExtra(WidgetUfes.MES, "${mes.plusMonths(1)}") })
        removeAllViews(R.id.wg_itens)
        setImageViewBitmap(R.id.wg_img, desenhar(mes, (largura - 34).coerceIn(150, 900), livre.coerceIn(90, 900)))
    }

    private fun mesFaltas(d: Widgets.Dados?, largura: Int, altura: Int): RemoteViews {
        val faltas = d?.diasComFalta.orEmpty()
        return mes(largura, altura - TOPO_DO_MES - 42) { mes, l, a -> WidgetDesenhos.mesFaltas(mes, hoje, d?.feriados.orEmpty(), faltas.keys, l, a, escala) }.apply {
            val mes = MesDoWidget.ler(ctx, id, hoje)
            val dias = faltas.keys.filter { YearMonth.from(it) == mes }.sorted()
            setContentDescription(R.id.wg_img, Widgets.nomeDoMes(mes) + ": " + if (dias.isEmpty()) "nenhum dia com falta" else "falta nos dias " + dias.joinToString(", ") { "${it.dayOfMonth}" })
            listOf(Triple(R.id.wg_faltei, Widgets.FaltaDeHoje.MARCAR, true), Triple(R.id.wg_desfazer, Widgets.FaltaDeHoje.DESFAZER, false)).forEach { (botao, quando, faltei) ->
                setViewVisibility(botao, if (d?.hojeFalta == quando) View.VISIBLE else View.GONE)
                setOnClickPendingIntent(botao, avisar(WidgetUfes.FALTEI_HOJE, "faltei/$faltei") { putExtra(WidgetUfes.DIA, "$hoje"); putExtra(WidgetUfes.FALTEI, faltei) })
            }
        }
    }

    private fun mesUfes(largura: Int, altura: Int): RemoteViews {
        // As datas embaixo só entram se o mês continuar legível.
        val escolhido = MesDoWidget.ler(ctx, id, hoje)
        val doMes = Widgets.destaquesDoMes(escolhido, hoje, ((altura - TOPO_DO_MES - 190) / 54).coerceIn(0, 2))
        return mes(largura, altura - TOPO_DO_MES - if (Widgets.eventosDoMes(escolhido).isEmpty()) 24 else doMes.size * 54) { mes, l, a -> WidgetDesenhos.mesUfes(mes, hoje, l, a, escala) }.apply {
            val mes = MesDoWidget.ler(ctx, id, hoje)
            setViewVisibility(R.id.wg_legenda, View.GONE)
            val eventos = Widgets.eventosDoMes(mes)
            setContentDescription(R.id.wg_img, Widgets.nomeDoMes(mes) + ": " + eventos.joinToString("; ") { "${it.nome}, ${periodo(it.inicio, it.fim)}" }.ifEmpty { "nenhuma data da UFES" })
            doMes.forEach { e ->
                addView(R.id.wg_itens, vista(R.layout.wg_evento).apply {
                    val cor = WidgetDesenhos.corDoEvento(e.tipo)
                    setTextViewText(R.id.wg_c1, "${e.inicio.dayOfMonth}")
                    setTextColor(R.id.wg_c1, cor)
                    setTextViewText(R.id.wg_c2, Widgets.mesCurto(e.inicio).uppercase())
                    if (Build.VERSION.SDK_INT >= 31) setColorStateList(R.id.wg_cal, "setBackgroundTintList", ColorStateList.valueOf((cor and 0xFFFFFF) or 0x33000000))
                    setTextViewText(R.id.wg_l1, e.nome)
                    setTextViewText(R.id.wg_l2, periodo(e.inicio, e.fim))
                })
            }
            if (eventos.isEmpty()) setViewVisibility(R.id.wg_vazio, View.VISIBLE)
        }
    }

    private fun periodo(a: LocalDate, b: LocalDate) = Widgets.diaMes(a) + if (a == b) "" else " a ${Widgets.diaMes(b)}"

    private companion object {
        /** Margens, título e linha do mês, em dp. */
        const val TOPO_DO_MES = 94
    }
}
