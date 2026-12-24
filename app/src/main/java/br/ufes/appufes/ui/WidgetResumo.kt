package br.ufes.appufes.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import br.ufes.appufes.AppUfes
import br.ufes.appufes.MainActivity
import br.ufes.appufes.R
import br.ufes.appufes.data.SituacaoDisciplina
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.EstadoAula
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.ResumoWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDateTime

/** Widget da tela inicial; cada widget mostra os itens escolhidos ao colocá-lo (ou em Ajustes › Widget). */
class WidgetResumo : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, gerenciador: AppWidgetManager, ids: IntArray) {
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { desenhar(ctx, gerenciador, ids) } finally { pendente.finish() }
        }
    }

    override fun onDeleted(ctx: Context, ids: IntArray) = ConfigWidget.esquecer(ctx, ids)

    /** Ao mudar de tamanho, o Android escolhe o layout certo sozinho; redesenha para garantir os dados. */
    override fun onAppWidgetOptionsChanged(ctx: Context, g: AppWidgetManager, id: Int, opcoes: android.os.Bundle) = onUpdate(ctx, g, intArrayOf(id))

    companion object {
        private val LINHAS = intArrayOf(
            R.id.widget_linha1, R.id.widget_linha2, R.id.widget_linha3, R.id.widget_linha4, R.id.widget_linha5, R.id.widget_linha6,
        )

        /** Chamado quando você sai do app, para o widget refletir o que mudou. */
        suspend fun atualizarTodos(ctx: Context) {
            val g = AppWidgetManager.getInstance(ctx)
            val ids = g.getAppWidgetIds(ComponentName(ctx, WidgetResumo::class.java))
            if (ids.isNotEmpty()) desenhar(ctx, g, ids)
        }

        /** Extra do Intent que abre o app na tela de um widget: uma rota aceita por [destinoDoAtalho]. */
        const val ATALHO = "atalho"

        private fun abrirApp(ctx: Context, atalho: String?, codigo: Int): PendingIntent {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (atalho != null) i.putExtra(ATALHO, atalho)
            return PendingIntent.getActivity(ctx, codigo, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        private fun escuro(ctx: Context) = when (Ajustes.temaSalvo(ctx)) {
            Ajustes.Tema.ESCURO -> true
            Ajustes.Tema.CLARO -> false
            Ajustes.Tema.SISTEMA -> (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }

        /** Monta um tamanho do widget com o tema e a cor de destaque escolhidos no app. */
        private fun vista(ctx: Context, layout: Int, linhas: List<String>, quantas: Int, botoes: Boolean): RemoteViews {
            val escuro = escuro(ctx)
            val texto = if (escuro) 0xFFE6ECE8.toInt() else 0xFF1B1F1D.toInt()
            val destaque = Ajustes.destaqueSalvo(ctx).cor.toInt()
            return RemoteViews(ctx.packageName, layout).apply {
                setInt(R.id.widget_raiz, "setBackgroundResource", if (escuro) R.drawable.widget_fundo else R.drawable.widget_fundo_claro)
                setTextColor(R.id.widget_titulo, destaque)
                LINHAS.take(quantas).forEachIndexed { i, campo ->
                    setTextViewText(campo, linhas.getOrElse(i) { "" })
                    setTextColor(campo, texto)
                    setViewVisibility(campo, if (i < linhas.size) View.VISIBLE else View.GONE)
                }
                setOnClickPendingIntent(R.id.widget_raiz, abrirApp(ctx, null, 0))
                if (botoes) {
                    setTextColor(R.id.widget_btn_falta, texto); setTextColor(R.id.widget_btn_nota, texto)
                    setOnClickPendingIntent(R.id.widget_btn_falta, abrirApp(ctx, "faltas", 1))
                    setOnClickPendingIntent(R.id.widget_btn_nota, abrirApp(ctx, "lancar", 2))
                }
            }
        }

        private suspend fun desenhar(ctx: Context, g: AppWidgetManager, ids: IntArray) {
            val dados = runCatching { dados(ctx) }.getOrNull()
            for (id in ids) {
                val linhas = dados?.invoke(ConfigWidget.doWidget(ctx, id)) ?: listOf("Abra o app para atualizar")
                val normal = vista(ctx, R.layout.widget_resumo, linhas, LINHAS.size, botoes = true)
                // Android 12+: layout menor (2 linhas, sem botões) quando o widget fica pequeno.
                val v = if (android.os.Build.VERSION.SDK_INT >= 31) RemoteViews(mapOf(
                    android.util.SizeF(100f, 40f) to vista(ctx, R.layout.widget_resumo_pequeno, linhas, 2, botoes = false),
                    android.util.SizeF(180f, 100f) to normal,
                )) else normal
                g.updateAppWidget(id, v)
            }
        }

        /** Lê o banco uma vez e devolve quem monta as linhas para os itens de cada widget. */
        private suspend fun dados(ctx: Context): (Set<ResumoWidget.Item>) -> List<String> {
            val banco = (ctx.applicationContext as AppUfes).banco
            val agora = LocalDateTime.now()
            val todas = banco.disciplinas().todas()
            val cr = MotorCR.calcular(
                todas.filter { it.contaNoCr && (it.notaFinal != null || it.situacao == SituacaoDisciplina.REPROVADO_FALTA) }
                    .map { MotorCR.Tentativa(it.notaFinal ?: BigDecimal.ZERO, it.creditos) },
            )
            val s = banco.semestres().atual().first() ?: return { itens -> if (ResumoWidget.Item.CR in itens) ResumoWidget.linhas(agora, emptyList(), emptyList(), emptyList(), setOf(ResumoWidget.Item.CR), cr) + "Nenhum semestre atual" else listOf("Nenhum semestre atual") }
            val materias = banco.disciplinas().listaDoSemestre(s.id).filter { !it.arquivada }
            val nomes = materias.associate { it.id to it.nome }
            val aulas = banco.frequencia().aulasDoSemestre(s.id).first()
            val proximas = aulas.filter { it.estado == EstadoAula.PREVISTA && it.disciplinaId in nomes }
                .map { ResumoWidget.Aula(nomes.getValue(it.disciplinaId), it.data, it.inicio, materias.first { m -> m.id == it.disciplinaId }.sala) }
            val provas = materias.flatMap { d ->
                banco.avaliacoes().listaDaDisciplina(d.id).filter { it.data != null && it.nota == null }.map { ResumoWidget.Prova(d.nome, it.nome, it.data!!) }
            }
            val folgas = materias.filter { it.cargaHoraria > 0 }.mapNotNull { d ->
                val dela = aulas.filter { it.disciplinaId == d.id }
                if (dela.isEmpty()) null
                else ResumoWidget.Folga(d.nome, MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora).faltasRestantes)
            }
            val necessarias = materias.filter { it.situacao == SituacaoDisciplina.CURSANDO }.mapNotNull { d ->
                val cfg = configNotas(d, banco.categorias().listaDaDisciplina(d.id), banco.categorias().listaExtras(d.id))
                val r = MotorNotas.calcular(banco.avaliacoes().listaDaDisciplina(d.id).map { it.item() }, d.regra, config = cfg)
                r.notaNecessariaNaFinal?.let { ResumoWidget.Necessaria(d.nome, it, true) }
                    ?: r.necessariaNasRestantes?.let { ResumoWidget.Necessaria(d.nome, it, false) }
            }
            return { itens -> ResumoWidget.linhas(agora, proximas, provas, folgas, itens, cr, necessarias) }
        }
    }
}
