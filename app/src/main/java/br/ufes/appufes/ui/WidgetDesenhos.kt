package br.ufes.appufes.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.Widgets
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/** As partes dos widgets que o Android não sabe montar com textos e linhas: a grade da semana e o mês, desenhados numa imagem. */
object WidgetDesenhos {
    private const val CELULA = 0xFF26262E.toInt()
    private const val VERMELHO = 0xFFFF4D6A.toInt()
    private const val SOBRE_VERDE = 0xFF06130B.toInt()
    private val MEDIO = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val NEGRITO = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

    fun corDoEvento(t: CalendarioUfes.Tipo): Int = when (t) {
        CalendarioUfes.Tipo.PROVAS -> VERMELHO
        CalendarioUfes.Tipo.FERIADO -> 0xFFFFB020.toInt()
        CalendarioUfes.Tipo.RECESSO -> 0xFFFF9F1C.toInt()
        CalendarioUfes.Tipo.PRAZO -> 0xFF2AD4FF.toInt()
        CalendarioUfes.Tipo.SEMESTRE -> Widgets.VERDE
    }

    private fun Int.comAlfa(a: Float) = (this and 0xFFFFFF) or ((a * 255).toInt() shl 24)

    /** [largura] e [altura] em dp; [e] = pixels por dp. */
    private inline fun imagem(largura: Int, altura: Int, e: Float, desenhar: (Canvas) -> Unit): Bitmap =
        Bitmap.createBitmap((largura * e).toInt(), (altura * e).toInt(), Bitmap.Config.ARGB_8888).also { desenhar(Canvas(it)) }

    private fun tinta(cor: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cor }
    private fun letra(tamanho: Float, cor: Int, tipo: Typeface, alinhamento: Paint.Align = Paint.Align.CENTER) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = tamanho; color = cor; typeface = tipo; textAlign = alinhamento }

    // ---------- grade da semana ----------

    private val DIAS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

    /** O mesmo visual da aba Faltas: blocos translúcidos com o nome curto na cor da matéria; o de agora tem contorno. */
    fun grade(horarios: List<Widgets.Horario>, g: Widgets.Grade, agora: LocalDateTime, largura: Int, altura: Int, e: Float): Bitmap = imagem(largura, altura, e) { cv ->
        val eixo = 20 * e; val topo = 18 * e; val vao = 3 * e
        val w = (cv.width - eixo - vao * (g.dias.size - 1)) / g.dias.size
        val alto = cv.height - topo - e
        val hora = alto / (g.horaFim - g.horaInicio)
        fun y(t: LocalTime) = topo + (t.hour + t.minute / 60f - g.horaInicio) * hora
        val horas = letra(9 * e, 0xFFA7A7B0.toInt(), Typeface.DEFAULT, Paint.Align.LEFT)
        for (h in g.horaInicio until g.horaFim) cv.drawText("%02d".format(h), 0f, topo + (h - g.horaInicio) * hora + 9 * e, horas)
        g.dias.forEachIndexed { j, dia ->
            val x = eixo + j * (w + vao)
            val hoje = dia == agora.dayOfWeek
            cv.drawText(DIAS[dia.value - 1], x + w / 2, 12 * e, letra(10.5f * e, if (hoje) Widgets.VERDE else Widgets.TEXTO, MEDIO))
            if (hoje) cv.drawRoundRect(RectF(x, topo, x + w, topo + alto), 7 * e, 7 * e, tinta(Widgets.VERDE.comAlfa(0.06f)))
            for (h in 1..g.horaFim - g.horaInicio) cv.drawRect(x, topo + h * hora - 1, x + w, topo + h * hora, tinta(0xFF26262C.toInt()))
            horarios.filter { it.dia == dia }.forEach { a ->
                val passou = hoje && a.fim <= agora.toLocalTime()
                val alfa = if (passou) 0.4f else 1f
                val r = RectF(x + 1, y(a.inicio) + e, x + w - 1, y(a.fim) - e)
                cv.drawRoundRect(r, 7 * e, 7 * e, tinta(misturar(a.materia.cor, 0xFF151519.toInt(), 0.25f).comAlfa(alfa)))
                if (hoje && !passou && a.inicio <= agora.toLocalTime()) {
                    cv.drawRoundRect(RectF(r).apply { inset(e, e) }, 6 * e, 6 * e, tinta(a.materia.cor).apply { style = Paint.Style.STROKE; strokeWidth = 2 * e })
                }
                val nome = letra(9.5f * e, a.materia.cor.comAlfa(alfa), MEDIO)
                val linha = 11 * e
                val comHora = r.height() >= 3 * linha
                val linhas = quebrar(a.materia.curto, nome, r.width() - 6 * e, ((r.height() - 3 * e) / linha).toInt().minus(if (comHora) 1 else 0).coerceIn(1, 3))
                var base = r.centerY() - (linhas.size + if (comHora) 1 else 0) * linha / 2 + 8.5f * e
                cv.save(); cv.clipRect(r)
                linhas.forEach { cv.drawText(it, r.centerX(), base, nome); base += linha }
                if (comHora) cv.drawText(TextUtils.ellipsize("${a.inicio}–${a.fim}", nome, r.width(), TextUtils.TruncateAt.END).toString(), r.centerX(), base, letra(8.5f * e, a.materia.cor.comAlfa(alfa * 0.84f), Typeface.DEFAULT))
                cv.restore()
            }
            if (hoje && agora.hour in g.horaInicio until g.horaFim) y(agora.toLocalTime()).let { cv.drawRect(x - e, it - e, x + w + e, it + e, tinta(0xFFFFFFFF.toInt())) }
        }
    }

    private fun misturar(a: Int, b: Int, t: Float): Int {
        fun canal(d: Int) = ((a shr d and 0xFF) * t + (b shr d and 0xFF) * (1 - t)).toInt() shl d
        return (0xFF shl 24) or canal(16) or canal(8) or canal(0)
    }

    /** Quebra em até [max] linhas; o que não couber na última termina em reticências. */
    private fun quebrar(texto: String, p: TextPaint, largura: Float, max: Int): List<String> {
        val linhas = mutableListOf<String>()
        texto.split(' ').forEach { palavra ->
            val junto = linhas.lastOrNull()?.let { "$it $palavra" }
            if (junto != null && (linhas.size == max || p.measureText(junto) <= largura)) linhas[linhas.lastIndex] = junto else linhas += palavra
        }
        return linhas.map { TextUtils.ellipsize(it, p, largura, TextUtils.TruncateAt.END).toString() }
    }

    // ---------- mês ----------

    private val SEMANA = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

    /** Medidas do mês: cabeçalho com os dias da semana e uma célula por dia. */
    private class Medidas(cv: Canvas, val semanas: List<List<LocalDate?>>, val e: Float) {
        val vao = 4 * e
        val topo = 18 * e
        val w = (cv.width - vao * 6) / 7
        val h = (cv.height - topo - vao * (semanas.size - 1)) / semanas.size
        fun celula(linha: Int, coluna: Int) = RectF(coluna * (w + vao), topo + linha * (h + vao), coluna * (w + vao) + w, topo + linha * (h + vao) + h)
    }

    private fun Canvas.dias(m: Medidas, hoje: LocalDate, apagarFimDeSemana: Boolean, semAula: (LocalDate) -> Boolean, falta: (LocalDate) -> Boolean) {
        val e = m.e
        SEMANA.forEachIndexed { i, s -> drawText(s, i * (m.w + m.vao) + m.w / 2, 11 * e, letra(10.5f * e, Widgets.APAGADO, NEGRITO)) }
        m.semanas.forEachIndexed { l, semana ->
            semana.forEachIndexed { c, dia ->
                if (dia == null) return@forEachIndexed
                val r = m.celula(l, c)
                val apagar = apagarFimDeSemana && dia.dayOfWeek >= DayOfWeek.SATURDAY && dia != hoje && !falta(dia) && !semAula(dia)
                val alfa = if (apagar) 0.55f else 1f
                drawRoundRect(r, 9 * e, 9 * e, tinta(CELULA.comAlfa(alfa)))
                if (semAula(dia)) listras(r, e)
                if (falta(dia)) drawRoundRect(r, 9 * e, 9 * e, tinta(VERMELHO.comAlfa(0.34f)))
                val numero = letra(12 * e, (if (dia == hoje) SOBRE_VERDE else Widgets.TEXTO).comAlfa(alfa), NEGRITO, Paint.Align.LEFT)
                val texto = "${dia.dayOfMonth}"
                val x = r.left + 7 * e
                if (dia == hoje) drawRoundRect(RectF(x - 4 * e, r.top + 3 * e, x + numero.measureText(texto) + 4 * e, r.top + 19 * e), 8 * e, 8 * e, tinta(Widgets.VERDE))
                drawText(texto, x, r.top + 15 * e, numero)
            }
        }
    }

    private fun Canvas.listras(r: RectF, e: Float) {
        save()
        clipPath(Path().apply { addRoundRect(r, 9 * e, 9 * e, Path.Direction.CW) })
        val p = tinta(Widgets.TEXTO.comAlfa(0.08f)).apply { strokeWidth = 3 * e }
        var x = r.left - r.height()
        while (x < r.right) { drawLine(x, r.bottom, x + r.height(), r.top, p); x += 9 * e }
        restore()
    }

    fun mesFaltas(mes: YearMonth, hoje: LocalDate, feriados: List<Widgets.Feriado>, faltas: Set<LocalDate>, largura: Int, altura: Int, e: Float): Bitmap = imagem(largura, altura, e) { cv ->
        cv.dias(Medidas(cv, Widgets.semanas(mes), e), hoje, true, { d -> feriados.any { d >= it.inicio && d <= it.fim } }, { it in faltas })
    }

    /** Evento de vários dias é um risco contínuo na cor dele; de um dia só, uma bolinha. */
    fun mesUfes(mes: YearMonth, hoje: LocalDate, largura: Int, altura: Int, e: Float): Bitmap = imagem(largura, altura, e) { cv ->
        val m = Medidas(cv, Widgets.semanas(mes), e)
        val eventos = CalendarioUfes.pistas(Widgets.eventosDoMes(mes))
        cv.dias(m, hoje, false, { d -> eventos.any { (ev, _) -> (ev.tipo == CalendarioUfes.Tipo.FERIADO || ev.tipo == CalendarioUfes.Tipo.RECESSO) && d >= ev.inicio && d <= ev.fim } }, { false })
        val pistas = (eventos.maxOfOrNull { it.second } ?: 0) + 1
        // Célula baixa (widget pequeno): os riscos se juntam e sobem, mas não somem.
        val passo = ((m.h - 22 * e) / pistas).coerceIn(4 * e, 9 * e)
        val inicio = minOf(22 * e, m.h - pistas * passo)
        val risco = minOf(5 * e, passo * 0.6f)
        m.semanas.forEachIndexed { l, semana ->
            val de = semana.first { it != null }!!
            val ate = semana.last { it != null }!!
            eventos.filter { (ev, _) -> ev.inicio <= ate && ev.fim >= de }.forEach { (ev, pista) ->
                val a = m.celula(l, semana.indexOf(maxOf(ev.inicio, de)))
                val b = m.celula(l, semana.indexOf(minOf(ev.fim, ate)))
                val y = a.top + inicio + pista * passo
                val cor = tinta(corDoEvento(ev.tipo))
                if (ev.inicio == ev.fim) cv.drawCircle(a.left + 10 * e, y + risco / 2, risco * 0.7f, cor)
                else {
                    // Continua na semana de antes ou de depois: encosta na borda e perde o canto redondo.
                    val x0 = if (ev.inicio < de) a.left else a.left + 6 * e
                    val x1 = if (ev.fim > ate) b.right else b.right - 6 * e
                    cv.drawRoundRect(RectF(x0, y, x1, y + risco), risco / 2, risco / 2, cor)
                    if (ev.inicio < de) cv.drawRect(x0, y, x0 + risco, y + risco, cor)
                    if (ev.fim > ate) cv.drawRect(x1 - risco, y, x1, y + risco, cor)
                }
            }
        }
    }
}
