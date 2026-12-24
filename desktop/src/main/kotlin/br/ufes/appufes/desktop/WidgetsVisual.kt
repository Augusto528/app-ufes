package br.ufes.appufes.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.ufes.appufes.dominio.CalendarioUfes
import br.ufes.appufes.dominio.LinksUfes
import br.ufes.appufes.dominio.Widgets
import br.ufes.appufes.ui.telas.hachura
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// A aparência dos widgets do Windows. O que cada um mostra vem de Widgets (núcleo), igual no celular.
// As cores são fixas e escuras: o widget fica sobre o papel de parede, não dentro do tema do app.

private val TINTA = Color(Widgets.TEXTO)
private val APAGADO = Color(Widgets.APAGADO)
private val VERDE = Color(Widgets.VERDE)
private val VERMELHO = Color(0xFFFF4D6A)
private val SOBRE_VERDE = Color(0xFF06130B)
private val SUP2 = Color(0xFF1D1D23)
private val SUP3 = Color(0xFF26262E)
private val LINHA = Color(0xFF2A2A33)
private val CELULA = Color.White.copy(alpha = 0.04f)
val FUNDO_WIDGET = Color(0xFF151519)

private fun icone(vararg partes: String): ImageVector = ImageVector.Builder(defaultWidth = 16.dp, defaultHeight = 16.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
    partes.forEach { addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
}.build()

private fun ret(x: Int, y: Int, w: Int, h: Int) = "M${x + 3} ${y}h${w - 6}a3 3 0 0 1 3 3v${h - 6}a3 3 0 0 1 -3 3h-${w - 6}a3 3 0 0 1 -3 -3v-${h - 6}a3 3 0 0 1 3 -3z"
private const val PASTA = "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"
private val CALENDARIO = icone(ret(3, 5, 18, 16), "M3 10h18M8 3v4M16 3v4")

/** Os widgets do Windows, na ordem da tela de escolha. [largura] em dp no tamanho 100%; [destino] é o que o ↗ abre. */
enum class WidgetPc(val titulo: String, val tom: Color, val icone: ImageVector, val largura: Int, val destino: PedidoPc) {
    MES_FALTAS("Calendário de faltas", VERMELHO, CALENDARIO, 520, PedidoPc(Aba.FALTAS)),
    MES_UFES("Calendário do mês da UFES", Color(0xFF2AD4FF), icone(PASTA, "M8 13h3M8 16h6"), 520, PedidoPc(Aba.CALENDARIOS)),
    GRADE("Grade de horário", Color(0xFFB388FF), icone(ret(3, 4, 18, 17), "M3 10h18M3 15.5h18M9 4v17"), 560, PedidoPc(Aba.FALTAS)),
    LANCAR("Lançar nota", Color(0xFF2FD46B), icone("M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"), 370, PedidoPc(tela = "lancar")),
    PASSAR("Para passar direto", Color(0xFFB6F03C), icone("M12 3l2.6 5.6 6 .7-4.5 4.1 1.2 6L12 16.4 6.7 19.4l1.2-6L3.4 9.3l6-.7z"), 370, PedidoPc()),
    HOJE("Aulas de hoje", Color(0xFF2AD4FF), icone("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0 -18z", "M12 7v5l3 2"), 330, PedidoPc(Aba.FALTAS)),
    CONTAGEM("Contagem", Color(0xFFFF4FA0), icone("M12 10v4l2.5 1.5M9 2h6", "M12 6a8 8 0 1 0 0 16a8 8 0 1 0 0 -16z"), 340, PedidoPc()),
    PROXIMAS("Próximas avaliações", Color(0xFF8B7BFF), CALENDARIO, 350, PedidoPc()),
    FALTAS("Faltas", Color(Widgets.AMARELO), icone("M4 12l5 5L20 6"), 350, PedidoPc(Aba.FALTAS)),
    NOTAS("Notas", VERDE, icone("M4 19V9M10 19V5M16 19v-7M22 19H2"), 350, PedidoPc(Aba.DESEMPENHO)),
    SEMANA("Semana", Color(0xFF2AD4FF), icone(ret(3, 4, 18, 17), "M9 4v17M15 4v17"), 390, PedidoPc(Aba.FALTAS)),
    UFES("Calendário UFES", Color(0xFFFF8A50), icone(PASTA, "M8 13h3M8 16h6"), 360, PedidoPc(Aba.CALENDARIOS)),
    SITES("Sites importantes", Color(0xFF4FC3F7), icone("M10 14a4.5 4.5 0 0 0 6.4 0l3.2-3.2a4.5 4.5 0 0 0-6.4-6.4L12 5.6", "M14 10a4.5 4.5 0 0 0-6.4 0l-3.2 3.2a4.5 4.5 0 0 0 6.4 6.4l1.2-1.2"), 370, PedidoPc(Aba.LINKS)),
}

/** O que os botões de um widget fazem. */
class AcoesWidget(val abrir: (PedidoPc) -> Unit, val faltarHoje: (Boolean) -> Unit, val site: (String) -> Unit)

// ---------- peças ----------

@Composable
private fun T(
    texto: String, tamanho: Double = 14.0, cor: Color = TINTA, peso: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier,
    manrope: Boolean = false, linhas: Int = 1, alinhar: TextAlign? = null, altura: Double = 1.4, espaco: Double = 0.0,
) = Text(
    texto, modifier, color = cor, fontSize = tamanho.sp, lineHeight = (tamanho * altura).sp, fontWeight = peso, textAlign = alinhar, maxLines = linhas, overflow = TextOverflow.Ellipsis,
    fontFamily = (if (manrope) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium).fontFamily, letterSpacing = espaco.em,
)

/** Fundo do widget: [base] mais um brilho da cor dele saindo do canto. */
fun Modifier.fundoWidget(base: Color, tom: Color): Modifier = drawBehind {
    drawRect(base)
    withTransform({ translate(size.width, 0f); scale(size.width * 1.2f, size.height * 0.8f, Offset.Zero) }) {
        drawRect(Brush.radialGradient(0f to tom.copy(alpha = 0.16f), 0.6f to tom.copy(alpha = 0f), center = Offset.Zero, radius = 1f), Offset(-1f, 0f), Size(1f, 1.25f))
    }
}

@Composable
private fun Ponto(cor: Color) = Box(Modifier.size(9.dp).clip(CircleShape).background(cor))

@Composable
private fun Vazio(texto: String) = T(texto, 13.5, APAGADO, modifier = Modifier.padding(vertical = 10.dp), linhas = 4)

@Composable
private fun Chip(texto: String, tom: Widgets.Tom = Widgets.Tom.NEUTRO) {
    val cor = Color(tom.cor)
    T(texto, 11.5, cor, FontWeight.Bold, Modifier.clip(CircleShape).background(if (tom == Widgets.Tom.NEUTRO) SUP3 else cor.copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
private fun Barra(partes: List<Pair<Float, Color>>, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(SUP3)) {
    partes.filter { it.first > 0f }.forEach { (f, cor) -> Box(Modifier.weight(f).fillMaxHeight().background(cor)) }
    (1f - partes.sumOf { it.first.toDouble() }.toFloat()).let { if (it > 0.001f) Spacer(Modifier.weight(it)) }
}

@Composable
private fun Divisoria(primeira: Boolean) { if (!primeira) Box(Modifier.fillMaxWidth().height(1.dp).background(LINHA)) }

/** Quadradinho com dia e mês, com a cor em cima. */
@Composable
private fun QuadroDia(dia: LocalDate, cor: Color) = Column(
    Modifier.width(46.dp).clip(RoundedCornerShape(11.dp)).background(SUP2).drawBehind { drawRect(cor, size = Size(size.width, 3.dp.toPx())) }.padding(top = 6.dp, bottom = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    T("${dia.dayOfMonth}", 17.0, peso = FontWeight.ExtraBold, manrope = true, altura = 1.1)
    T(Widgets.mesCurto(dia).uppercase(), 10.5, APAGADO, FontWeight.Bold)
}

@Composable
private fun LinhaDia(primeira: Boolean, dia: LocalDate, cor: Color, titulo: String, texto: String, hoje: LocalDate) {
    Divisoria(primeira)
    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuadroDia(dia, cor)
        Column(Modifier.weight(1f)) { T(titulo, 14.0, peso = FontWeight.Bold); T(texto, 12.5, APAGADO) }
        Chip(Widgets.quando(hoje, dia), Widgets.tomDoPrazo(hoje, dia))
    }
}

// ---------- os widgets ----------

/** Um widget inteiro (sem o fundo). [lado] some quando os botões aparecem em cima dele; [cabecalho] recebe o arrastar. */
@Composable
fun ConteudoWidget(w: WidgetPc, d: Widgets.Dados?, agora: LocalDateTime, acoes: AcoesWidget, cabecalho: Modifier = Modifier, mostrarLado: Boolean = true) {
    val hoje = agora.toLocalDate()
    val aulas = if (w == WidgetPc.HOJE && d?.semestre != null) Widgets.aulasDoDia(d.aulas, d.feriados, agora) else null
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
        Row(cabecalho.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(w.tom.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { Icon(w.icone, null, Modifier.size(16.dp), tint = w.tom) }
            T(aulas?.titulo ?: w.titulo, 15.0, peso = FontWeight.ExtraBold, manrope = true, espaco = -0.02, modifier = Modifier.weight(1f))
            lado(w, d, agora, aulas)?.let { T(it, 12.0, APAGADO, FontWeight.SemiBold, Modifier.alpha(if (mostrarLado) 1f else 0f)) }
        }
        when {
            w == WidgetPc.SITES -> Sites(acoes)
            w == WidgetPc.MES_UFES -> MesUfes(hoje)
            w == WidgetPc.UFES -> ListaUfes(hoje)
            d == null -> Vazio("Carregando seus dados…")
            d.semestre == null -> Vazio("Crie um semestre no app e marque-o como atual.")
            else -> when (w) {
                WidgetPc.MES_FALTAS -> MesFaltas(d, hoje, acoes)
                WidgetPc.GRADE -> Grade(d, agora)
                WidgetPc.LANCAR -> Lancar(d, hoje, acoes)
                WidgetPc.PASSAR -> Passar(d, hoje)
                WidgetPc.HOJE -> AulasDeHoje(aulas!!)
                WidgetPc.CONTAGEM -> Contagem(d, hoje)
                WidgetPc.PROXIMAS -> Widgets.proximas(d.semNota, hoje).take(5).let { l ->
                    if (l.isEmpty()) Vazio("Nada marcado daqui para frente.")
                    l.forEachIndexed { i, p -> LinhaDia(i == 0, p.data!!, Color(p.materia.cor), p.nome, p.materia.nome, hoje) }
                }
                WidgetPc.FALTAS -> Faltas(d)
                WidgetPc.NOTAS -> Notas(d)
                else -> Semana(d, agora)
            }
        }
    }
}

private fun lado(w: WidgetPc, d: Widgets.Dados?, agora: LocalDateTime, aulas: Widgets.AulasDoDia?): String? {
    val hoje = agora.toLocalDate()
    if (w == WidgetPc.UFES) return CalendarioUfes.eventos.count { hoje >= it.inicio && hoje <= it.fim }.takeIf { it > 0 }?.let { "$it em andamento" }
    if (d?.semestre == null) return null
    return when (w) {
        WidgetPc.GRADE -> Widgets.ladoDaGrade(d.horarios, agora)
        WidgetPc.LANCAR -> Widgets.aLancar(d.semNota, hoje).sumOf { it.provas.size }.takeIf { it > 0 }?.let { "$it sem nota" }
        WidgetPc.PASSAR -> d.passar.firstOrNull()?.let { "meta: média ${Widgets.decimal(it.meta, 1)}" }
        WidgetPc.HOJE -> aulas?.dia
        WidgetPc.PROXIMAS -> Widgets.proximas(d.semNota, hoje).take(5).size.let { if (it == 0) null else if (it == 1) "1 próxima" else "$it próximas" }
        WidgetPc.FALTAS -> "mín. 75% de presença"
        WidgetPc.NOTAS -> d.semestre + if (d.notas.parcial) " · parcial" else ""
        WidgetPc.SEMANA -> Widgets.grade(d.horarios)?.let { "%02dh–${it.horaFim}h".format(it.horaInicio) }
        else -> null
    }
}

@Composable
private fun AulasDeHoje(r: Widgets.AulasDoDia) {
    r.vazio?.let { Vazio(it) }
    r.linhas.forEach { l ->
        val a = l.aula
        val cor = Color(a.materia.cor)
        Row(Modifier.padding(vertical = 6.dp).height(IntrinsicSize.Min).alpha(if (l.estado == Widgets.EstadoLinha.PASSOU) 0.4f else 1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.width(46.dp), horizontalAlignment = Alignment.End) { T("${a.inicio}", 13.0, peso = FontWeight.Bold, manrope = true); T("${a.fim}", 11.5, APAGADO, FontWeight.SemiBold) }
            Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(cor))
            Column {
                T(a.materia.nome, 14.0, peso = FontWeight.Bold)
                val info = when { l.estado == Widgets.EstadoLinha.AGORA -> "agora · termina em ${l.falta}"; l.falta != null -> "começa em ${l.falta}"; else -> null }
                T(listOfNotNull(info, a.sala.ifBlank { null }).joinToString(" · "), 12.5, if (l.estado == Widgets.EstadoLinha.AGORA) cor else APAGADO, if (l.estado == Widgets.EstadoLinha.AGORA) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun Faltas(d: Widgets.Dados) {
    if (d.faltas.isEmpty()) Vazio("Coloque a carga horária das matérias para ver o limite de faltas.")
    d.faltas.forEach { f ->
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ponto(Color(f.materia.cor))
                T(f.materia.nome, 13.5, peso = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                T(f.texto, 12.5, APAGADO, FontWeight.SemiBold)
            }
            val certas = (f.horas.toFloat() / f.limite).coerceAtMost(1f)
            Barra(listOf(certas to Color(f.tom.cor), (f.incertas.toFloat() / f.limite).coerceAtMost(1f - certas) to Color(f.tom.cor).copy(alpha = 0.4f)))
        }
    }
}

@Composable
private fun Notas(d: Widgets.Dados) {
    val n = d.notas
    val v = n.crSemestre ?: n.media
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(118.dp).drawBehind {
            val traco = 11.dp.toPx()
            val canto = Offset((size.width - 96.dp.toPx()) / 2, (size.height - 96.dp.toPx()) / 2)
            val lado = Size(96.dp.toPx(), 96.dp.toPx())
            drawArc(SUP3, 0f, 360f, false, canto, lado, style = Stroke(traco))
            v?.let { drawArc(Brush.linearGradient(listOf(VERDE, Color(0xFF2AD4FF)), canto, canto + Offset(lado.width, lado.height)), -90f, 36f * it.toFloat().coerceIn(0f, 10f), false, canto, lado, style = Stroke(traco, cap = StrokeCap.Round)) }
        }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T(Widgets.decimal(v, 2, RoundingMode.DOWN), 24.0, peso = FontWeight.ExtraBold, manrope = true, altura = 1.15)
                T("CR do\nsemestre", 9.0, APAGADO, FontWeight.SemiBold, linhas = 2, alinhar = TextAlign.Center, altura = 1.2)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column { T(Widgets.decimal(n.crAcumulado, 2, RoundingMode.DOWN), 22.0, VERDE, FontWeight.ExtraBold, manrope = true, altura = 1.1); T("CR acumulado", 12.0, APAGADO) }
            Column { T(Widgets.decimal(n.media, 2), 22.0, peso = FontWeight.ExtraBold, manrope = true, altura = 1.1); T("média simples das notas", 12.0, APAGADO) }
        }
    }
    if (n.materias.isNotEmpty()) Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        n.materias.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T(m.materia.nome, 13.0, peso = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Barra(listOf((m.valor.toFloat() / 10).coerceIn(0f, 1f) to Color(m.materia.cor)), Modifier.width(110.dp))
                T(Widgets.decimal(m.valor, 1), 13.0, if (m.atencao) Color(Widgets.AMARELO) else TINTA, FontWeight.Bold, Modifier.width(34.dp), manrope = true, alinhar = TextAlign.End)
            }
        }
    }
}

private fun encurtar(s: String, n: Int) = if (s.length > n) s.take(n - 1) + "…" else s

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Contagem(d: Widgets.Dados, hoje: LocalDate) {
    val l = Widgets.proximas(d.semNota, hoje)
    val p = l.firstOrNull() ?: return Vazio("Sem avaliações marcadas. Aproveite! ✨")
    val dias = ChronoUnit.DAYS.between(hoje, p.data)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            T(if (dias == 0L) "Hoje" else "$dias", 64.0, WidgetPc.CONTAGEM.tom, FontWeight.ExtraBold, Modifier.height(58.dp).wrapContentHeight(unbounded = true), manrope = true, espaco = -0.04)
            if (dias > 0) T(if (dias == 1L) "dia" else "dias", 13.0, APAGADO, FontWeight.Bold)
        }
        Column { T(p.nome, 16.0, peso = FontWeight.Bold, linhas = 2); T("${p.materia.nome} · ${Widgets.nomeDoDia(p.data!!).lowercase()}, ${Widgets.diaMes(p.data!!)}", 13.0, APAGADO, linhas = 2) }
    }
    if (l.size > 1) FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        l.drop(1).take(3).forEach { x ->
            T("${encurtar(x.nome, 22)} · ${Widgets.quando(hoje, x.data!!)}", 11.5, peso = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).background(SUP3).drawBehind { drawRect(Color(x.materia.cor), size = Size(3.dp.toPx(), size.height)) }.padding(start = 10.dp, end = 7.dp, top = 2.dp, bottom = 2.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Passar(d: Widgets.Dados, hoje: LocalDate) {
    if (d.passar.isEmpty()) Vazio("Cadastre as matérias do semestre no app.")
    d.passar.forEachIndexed { i, p ->
        Divisoria(i == 0)
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ponto(Color(p.materia.cor))
                T(p.materia.nome, 14.0, peso = FontWeight.Bold, modifier = Modifier.weight(1f))
                T((p.media?.let { "hoje ${Widgets.decimal(it, 1)}" } ?: "sem nota") + p.porcento?.let { " · $it% no que falta" }.orEmpty(), 12.0, APAGADO)
            }
            if (p.minimos.isEmpty()) T(p.texto, 12.5, if (p.tom == Widgets.Tom.NEUTRO) APAGADO else Color(p.tom.cor), modifier = Modifier.padding(start = 17.dp, top = 4.dp), linhas = 3)
            else FlowRow(Modifier.padding(start = 17.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.minimos.forEach { m ->
                    val perto = m.data?.let { ChronoUnit.DAYS.between(hoje, it) in 0..14 } == true
                    Row(Modifier.clip(RoundedCornerShape(10.dp)).background(SUP2).padding(horizontal = 9.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        T(encurtar(m.nome, 24), 12.5, modifier = Modifier.alignByBaseline())
                        T(Widgets.decimal(m.precisa, 1), 15.0, Color(p.tom.cor), FontWeight.ExtraBold, Modifier.alignByBaseline(), manrope = true)
                        T("de ${m.maximaTexto}" + if (perto) " · ${Widgets.quando(hoje, m.data!!)}" else "", 11.5, APAGADO, modifier = Modifier.alignByBaseline())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Lancar(d: Widgets.Dados, hoje: LocalDate, acoes: AcoesWidget) {
    val grupos = Widgets.aLancar(d.semNota, hoje)
    if (grupos.isEmpty()) Vazio(Widgets.nadaALancar(d.semNota, hoje))
    grupos.take(4).forEachIndexed { i, g ->
        val cor = Color(g.materia.cor)
        val abrir = { acoes.abrir(PedidoPc(materia = g.materia.id)) }
        Divisoria(i == 0)
        Column(Modifier.padding(vertical = 9.dp)) {
            Row(Modifier.clickable(onClick = abrir), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Ponto(cor)
                T(g.materia.nome, 14.0, peso = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(Modifier.size(22.dp).clip(CircleShape).background(cor.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { T("${g.provas.size}", 12.0, cor, FontWeight.ExtraBold) }
            }
            FlowRow(Modifier.padding(start = 18.dp, top = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                (g.provas.take(3).map { encurtar(it.nome, 16) to TINTA } + if (g.provas.size > 3) listOf("+${g.provas.size - 3}" to APAGADO) else emptyList()).forEach { (t, c) ->
                    T(t, 12.0, c, FontWeight.SemiBold, Modifier.clip(RoundedCornerShape(9.dp)).background(SUP2).clickable(onClick = abrir).padding(horizontal = 9.dp, vertical = 4.dp))
                }
            }
        }
    }
    val resto = grupos.size - 4
    if (resto > 0) T("e mais $resto " + if (resto == 1) "matéria" else "matérias", 12.5, APAGADO, modifier = Modifier.fillMaxWidth(), alinhar = TextAlign.Center)
    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { Botao("+ Lançar nota", verde = true) { acoes.abrir(PedidoPc(tela = "lancar")) } }
}

@Composable
private fun Botao(texto: String, verde: Boolean = false, descricao: String? = null, clique: () -> Unit) = Box(
    Modifier.height(36.dp).clip(CircleShape).background(if (verde) VERDE else Color.White.copy(alpha = 0.10f)).clickable(onClick = clique)
        .semantics { descricao?.let { contentDescription = it } }.padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
) { T(texto, 13.5, if (verde) SOBRE_VERDE else TINTA, FontWeight.Bold) }

@Composable
private fun ListaUfes(hoje: LocalDate) {
    val l = CalendarioUfes.eventos.filter { it.fim >= hoje }
    val agora = l.filter { it.inicio <= hoje }
    val depois = l.filter { it.inicio > hoje }.take(maxOf(2, 5 - agora.size))
    if (l.isEmpty()) Vazio("Nenhuma data da UFES daqui para frente.")
    fun cor(e: CalendarioUfes.Evento) = when (e.tipo) {
        CalendarioUfes.Tipo.PRAZO -> Color(0xFFFF8A50)
        CalendarioUfes.Tipo.FERIADO, CalendarioUfes.Tipo.RECESSO -> Color(0xFF4FC3F7)
        else -> Color(0xFFB388FF)
    }
    agora.forEach { e ->
        val faltam = ChronoUnit.DAYS.between(hoje, e.fim)
        val total = ChronoUnit.DAYS.between(e.inicio, e.fim) + 1
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ponto(cor(e))
                T(e.nome, 13.5, peso = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Chip(when (faltam) { 0L -> "último dia"; 1L -> "termina amanhã"; else -> "faltam $faltam dias" }, Widgets.tomDoPrazo(hoje, e.fim))
            }
            Barra(listOf((total - faltam).toFloat() / total to cor(e)))
        }
    }
    depois.forEachIndexed { i, e ->
        val tipo = when (e.tipo) { CalendarioUfes.Tipo.PRAZO -> "Prazo"; CalendarioUfes.Tipo.FERIADO, CalendarioUfes.Tipo.RECESSO -> "Sem aula"; else -> "Evento" }
        LinhaDia(i == 0, e.inicio, cor(e), e.nome, tipo + if (e.fim != e.inicio) " · até ${Widgets.diaMes(e.fim)}" else "", hoje)
    }
}

@Composable
private fun Sites(acoes: AcoesWidget) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    LinksUfes.todos.take(12).chunked(3).forEach { linha ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            linha.forEach { s ->
                val cor = Color(Widgets.corDoSite(Widgets.hospedeiro(s.url)))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(SUP2).clickable { acoes.site(s.url) }.padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(cor.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { T(s.nome.take(1), 15.0, cor, FontWeight.ExtraBold, manrope = true) }
                    T(s.nome, 12.5, peso = FontWeight.SemiBold)
                }
            }
            repeat(3 - linha.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

// ---------- semana ----------

private val DIAS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
private fun horasDesde(h: Int, t: LocalTime) = t.hour + t.minute / 60f - h

@Composable
private fun Grade(d: Widgets.Dados, agora: LocalDateTime) {
    val g = Widgets.grade(d.horarios) ?: return Vazio("Nenhuma aula no horário ainda. Importe o PDF de horário no app.")
    val horas = g.horaFim - g.horaInicio
    val h = if (horas > 9) 36.dp else 44.dp
    val hora = agora.toLocalTime()
    Row(Modifier.padding(start = 28.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        g.dias.forEach { T(DIAS[it.value - 1], 13.0, if (it == agora.dayOfWeek) VERDE else TINTA, FontWeight.SemiBold, Modifier.weight(1f), alinhar = TextAlign.Center) }
    }
    Row(Modifier.height(h * horas), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(Modifier.width(24.dp)) { for (i in 0 until horas) Box(Modifier.height(h)) { T("%02d".format(g.horaInicio + i), 11.0, Color(0xFFA7A7B0)) } }
        g.dias.forEach { dia ->
            val hoje = dia == agora.dayOfWeek
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (hoje) VERDE.copy(alpha = 0.05f) else Color.Transparent)
                    .drawBehind { for (i in 1..horas) drawRect(Color(0xFF26262C), Offset(0f, h.toPx() * i - 1.dp.toPx()), Size(size.width, 1.dp.toPx())) },
            ) {
                d.horarios.filter { it.dia == dia }.forEach { a ->
                    val cor = Color(a.materia.cor)
                    val dura = horasDesde(a.inicio.hour, a.fim) - a.inicio.minute / 60f
                    val passou = hoje && a.fim <= hora
                    Column(
                        Modifier.offset(y = h * horasDesde(g.horaInicio, a.inicio) + 1.dp).padding(horizontal = 1.dp).fillMaxWidth().height(h * dura - 2.dp).alpha(if (passou) 0.4f else 1f)
                            .clip(RoundedCornerShape(8.dp)).background(cor.copy(alpha = 0.25f)).let { m -> if (hoje && !passou && a.inicio <= hora) m.border(2.dp, cor, RoundedCornerShape(8.dp)) else m }.padding(horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        T(a.materia.curto, 11.0, cor, FontWeight.SemiBold, linhas = if (dura >= 1.5f) 3 else 2, alinhar = TextAlign.Center, altura = 1.2)
                        if (dura >= 1.5f) T("${a.inicio}–${a.fim}", 10.5, cor.copy(alpha = 0.85f), FontWeight.Medium, altura = 1.2)
                    }
                }
                if (hoje && agora.hour in g.horaInicio until g.horaFim) Box(Modifier.offset(y = h * horasDesde(g.horaInicio, hora) - 1.dp).fillMaxWidth().height(2.dp).background(Color.White))
            }
        }
    }
}

@Composable
private fun Semana(d: Widgets.Dados, agora: LocalDateTime) {
    val g = Widgets.grade(d.horarios) ?: return Vazio("Nenhuma aula no horário ainda.")
    val h = 200.dp / (g.horaFim - g.horaInicio)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        g.dias.forEach { dia ->
            val hoje = dia == agora.dayOfWeek
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(DIAS[dia.value - 1].uppercase(), 11.0, if (hoje) VERDE else APAGADO, FontWeight.Bold, Modifier.fillMaxWidth(), alinhar = TextAlign.Center)
                Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)).background(SUP2)) {
                    d.horarios.filter { it.dia == dia }.forEach { a ->
                        T(a.materia.curto.replace(".", ""), 10.0, Color(0xFF0C0C0F), FontWeight.Bold, linhas = 3, altura = 1.15,
                            modifier = Modifier.offset(y = h * horasDesde(g.horaInicio, a.inicio)).padding(horizontal = 3.dp).fillMaxWidth().height(h * (horasDesde(a.inicio.hour, a.fim) - a.inicio.minute / 60f) - 2.dp)
                                .clip(RoundedCornerShape(6.dp)).background(Color(a.materia.cor)).padding(horizontal = 4.dp, vertical = 3.dp))
                    }
                    if (hoje) {
                        if (agora.hour in g.horaInicio until g.horaFim) Box(Modifier.offset(y = h * horasDesde(g.horaInicio, agora.toLocalTime())).fillMaxWidth().height(2.dp).background(Color.White))
                        Box(Modifier.matchParentSize().border(2.dp, VERDE, RoundedCornerShape(10.dp)))
                    }
                }
            }
        }
    }
}

// ---------- calendários do mês ----------

/** Linha do mês com ‹ Hoje › e os dias da semana. */
@Composable
private fun CabecalhoMes(mes: YearMonth, hoje: LocalDate, ir: (YearMonth) -> Unit) {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        T(Widgets.nomeDoMes(mes), 16.0, peso = FontWeight.ExtraBold, manrope = true, espaco = -0.02, modifier = Modifier.weight(1f))
        Botao("‹", descricao = "Mês anterior") { ir(mes.minusMonths(1)) }
        Botao("Hoje", descricao = "Voltar para hoje") { ir(YearMonth.from(hoje)) }
        Botao("›", descricao = "Próximo mês") { ir(mes.plusMonths(1)) }
    }
    Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb").forEach { T(it, 12.0, APAGADO, FontWeight.Bold, Modifier.weight(1f), alinhar = TextAlign.Center) }
    }
}

@Composable
private fun Numero(dia: LocalDate, hoje: LocalDate) = Box(if (dia == hoje) Modifier.clip(CircleShape).background(VERDE).padding(horizontal = 7.dp) else Modifier.padding(horizontal = 3.dp)) {
    T("${dia.dayOfMonth}", 13.0, if (dia == hoje) SOBRE_VERDE else TINTA, FontWeight.ExtraBold)
}

private fun Modifier.escolhido(sim: Boolean) = if (sim) border(2.dp, TINTA, RoundedCornerShape(10.dp)) else this

@Composable
private fun DiaEscolhido(dia: LocalDate, conteudo: @Composable () -> Unit) = Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Divisoria(false)
    T("${Widgets.nomeDoDia(dia)}${if (dia.dayOfWeek < DayOfWeek.SATURDAY) "-feira" else ""}, ${dia.dayOfMonth} de ${Widgets.nomeDoMes(YearMonth.from(dia)).substringBefore(" de").lowercase()}", 13.5, peso = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    conteudo()
}

@Composable
private fun MesFaltas(d: Widgets.Dados, hoje: LocalDate, acoes: AcoesWidget) {
    var mes by remember(hoje) { mutableStateOf(YearMonth.from(hoje)) }
    var escolhido by remember(hoje) { mutableStateOf<LocalDate?>(null) }
    fun semAula(dia: LocalDate) = d.feriados.firstOrNull { dia >= it.inicio && dia <= it.fim }?.nome
    CabecalhoMes(mes, hoje) { mes = it; escolhido = null }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Widgets.semanas(mes).forEach { semana ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                semana.forEach { dia ->
                    if (dia == null) Spacer(Modifier.weight(1f).height(64.dp)) else {
                        val feriado = semAula(dia)
                        val faltas = d.diasComFalta[dia].orEmpty().size
                        val sinal = feriado != null || faltas > 0
                        Column(
                            Modifier.weight(1f).fillMaxHeight().alpha(if (dia.dayOfWeek >= DayOfWeek.SATURDAY && !sinal && dia != hoje) 0.55f else 1f).clip(RoundedCornerShape(10.dp)).background(CELULA)
                                .let { m -> if (feriado != null) m.hachura(Color.White.copy(alpha = 0.06f)) else m }
                                .let { m -> if (faltas > 0) m.background(VERMELHO.copy(alpha = 0.34f)) else m }.escolhido(dia == escolhido)
                                .let { m -> if (sinal) m.clickable { escolhido = if (escolhido == dia) null else dia } else m }.height(64.dp).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Numero(dia, hoje)
                            if (feriado != null) T(feriado, 11.0, APAGADO, linhas = 2, altura = 1.3)
                            else if (faltas > 0) T(if (faltas == 1) "1 falta" else "$faltas faltas", 11.0, lerp(VERMELHO, TINTA, 0.4f), FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.padding(top = 10.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(VERMELHO.copy(alpha = 0.4f)))
        T("dia com falta", 12.5, APAGADO, modifier = Modifier.padding(start = 6.dp, end = 14.dp))
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(CELULA).hachura(Color.White.copy(alpha = 0.10f)))
        T("dia sem aula", 12.5, APAGADO, modifier = Modifier.padding(start = 6.dp).weight(1f))
        when (d.hojeFalta) {
            Widgets.FaltaDeHoje.MARCAR -> Botao("Faltei hoje", verde = true) { acoes.faltarHoje(true) }
            Widgets.FaltaDeHoje.DESFAZER -> Botao("Desfazer") { acoes.faltarHoje(false) }
            Widgets.FaltaDeHoje.SEM_AULA -> Unit
        }
    }
    escolhido?.let { dia ->
        DiaEscolhido(dia) {
            semAula(dia)?.let { T("Sem aula: $it", 13.0, APAGADO, linhas = 2) }
            d.diasComFalta[dia]?.let { l -> T("Faltou em ${l.map { it.materia }.distinct().joinToString(" e ")} (${l.sumOf { it.horas }} h)", 13.0, APAGADO, linhas = 3) }
        }
    }
}

private fun corDoEvento(t: CalendarioUfes.Tipo): Color = when (t) {
    CalendarioUfes.Tipo.PROVAS -> VERMELHO
    CalendarioUfes.Tipo.FERIADO -> Color(0xFFFFB020)
    CalendarioUfes.Tipo.RECESSO -> Color(0xFFFF9F1C)
    CalendarioUfes.Tipo.PRAZO -> Color(0xFF2AD4FF)
    CalendarioUfes.Tipo.SEMESTRE -> VERDE
}

@Composable
private fun MesUfes(hoje: LocalDate) {
    var mes by remember(hoje) { mutableStateOf(YearMonth.from(hoje)) }
    var escolhido by remember(hoje) { mutableStateOf<LocalDate?>(null) }
    val eventos = remember(mes) { CalendarioUfes.pistas(Widgets.eventosDoMes(mes)) }
    val altura = maxOf(84, 32 + 24 * ((eventos.maxOfOrNull { it.second } ?: 0) + 1) + 4).dp
    CabecalhoMes(mes, hoje) { mes = it; escolhido = null }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Widgets.semanas(mes).forEach { semana ->
            BoxWithConstraints(Modifier.fillMaxWidth().height(altura).clipToBounds()) {
                val dia0: Dp = (maxWidth - 24.dp) / 7
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    semana.forEach { dia ->
                        if (dia == null) Spacer(Modifier.weight(1f)) else {
                            val delas = eventos.map { it.first }.filter { dia >= it.inicio && dia <= it.fim }
                            Box(
                                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(CELULA)
                                    .let { m -> if (delas.any { it.tipo == CalendarioUfes.Tipo.FERIADO || it.tipo == CalendarioUfes.Tipo.RECESSO }) m.hachura(Color.White.copy(alpha = 0.06f)) else m }
                                    .escolhido(dia == escolhido).let { m -> if (delas.isNotEmpty()) m.clickable { escolhido = if (escolhido == dia) null else dia } else m }.padding(6.dp),
                            ) { Numero(dia, hoje) }
                        }
                    }
                }
                val de = semana.first { it != null }!!
                val ate = semana.last { it != null }!!
                eventos.filter { (e, _) -> e.inicio <= ate && e.fim >= de }.forEach { (e, pista) ->
                    // Continua na semana de antes ou de depois: encosta na borda e perde o canto redondo.
                    val vem = e.inicio < de
                    val vai = e.fim > ate
                    val x = (dia0 + 4.dp) * semana.indexOf(maxOf(e.inicio, de)) + if (vem) 0.dp else 5.dp
                    val fim = (dia0 + 4.dp) * semana.indexOf(minOf(e.fim, ate)) + dia0 - if (vai) 0.dp else 5.dp
                    val a = if (vem) 0.dp else 6.dp
                    val b = if (vai) 0.dp else 6.dp
                    Box(Modifier.offset(x, 32.dp + 24.dp * pista).width(fim - x).height(20.dp).clip(RoundedCornerShape(a, b, b, a)).background(corDoEvento(e.tipo).copy(alpha = 0.32f).compositeOver(SUP2)).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                        T(e.nome, 11.5, peso = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    if (eventos.isEmpty()) T("Nenhuma data da UFES neste mês.", 13.0, APAGADO, modifier = Modifier.padding(top = 10.dp))
    escolhido?.let { dia ->
        DiaEscolhido(dia) {
            eventos.map { it.first }.filter { dia >= it.inicio && dia <= it.fim }.forEach { e ->
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.width(48.dp).clip(RoundedCornerShape(14.dp)).background(corDoEvento(e.tipo).copy(alpha = 0.2f)).padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        T("${e.inicio.dayOfMonth}", 18.0, corDoEvento(e.tipo), FontWeight.ExtraBold, manrope = true, altura = 1.1)
                        T(Widgets.mesCurto(e.inicio).uppercase(), 10.5, APAGADO, FontWeight.SemiBold)
                    }
                    Column {
                        T(e.nome, 14.0, peso = FontWeight.Bold, linhas = 2, altura = 1.3)
                        T(Widgets.diaMes(e.inicio) + if (e.fim != e.inicio) " a ${Widgets.diaMes(e.fim)}" else "", 12.5, APAGADO)
                    }
                }
            }
        }
    }
}
