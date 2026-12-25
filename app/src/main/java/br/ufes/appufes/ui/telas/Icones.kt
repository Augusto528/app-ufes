package br.ufes.appufes.ui.telas

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones de traço das abas, desenhados para o app: mesma grossura e cantos redondos em todas. O PC usa os mesmos. */
object Icones {
    val Materias = icone(ret(3, 3, 7, 9), ret(14, 3, 7, 5), ret(14, 12, 7, 9), ret(3, 16, 7, 5))
    val Faltas = icone(ret(3, 5, 18, 16, 3), "M3 10h18M8 3v4M16 3v4M9 15l2 2 4-4")
    val Planejar = icone(ret(3, 4, 18, 17, 3), "M3 9h18M9 9v12M15 9v12M11 14h2")
    val Calendarios = icone(ret(3, 5, 18, 16, 3), "M3 10h18M8 3v4M16 3v4")
    val Carga = icone(ret(5, 3, 14, 18, 3), "M9 8h6M9 12h6M9 16h3")
    val Atividades = icone("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z", "M14 3v5h5M9 14l2 2 4-4")
    val Simular = icone(ret(5, 3, 14, 18, 3), "M9 7h6M9 12h.01M12 12h.01M15 12h.01M9 16h.01M12 16h.01M15 16h.01")
    val Desempenho = icone("M3 17l6-6 4 4 8-8", "M15 7h6v6")
    val Anexos = icone("M20 11l-8.5 8.5a5 5 0 0 1-7-7L13 4a3.3 3.3 0 0 1 4.7 4.7l-8.5 8.5a1.7 1.7 0 0 1-2.4-2.4L14.5 7")
    val Professores = icone(circ(9, 8, 3), "M3 20c.5-3.5 2.9-5.5 6-5.5s5.5 2 6 5.5", "M16 5.2a3 3 0 0 1 0 5.6M18 14.8c1.7.8 2.7 2.6 3 5.2")
    val Links = icone("M10 14a4.5 4.5 0 0 0 6.4 0l3.2-3.2a4.5 4.5 0 0 0-6.4-6.4L12 5.6", "M14 10a4.5 4.5 0 0 0-6.4 0l-3.2 3.2a4.5 4.5 0 0 0 6.4 6.4l1.2-1.2")
    val Ajustes = icone("M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h.01", circ(16, 6, 2), circ(10, 12, 2), circ(18, 18, 2))
    val Mais = icone(ret(3, 3, 7, 7), ret(14, 3, 7, 7), ret(3, 14, 7, 7), ret(14, 14, 7, 7))
    val Sino = icone("M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")

    private fun ret(x: Int, y: Int, l: Int, a: Int, r: Int = 2) =
        "M${x + r} ${y}h${l - 2 * r}a$r $r 0 0 1 $r ${r}v${a - 2 * r}a$r $r 0 0 1 -$r ${r}h${2 * r - l}a$r $r 0 0 1 -$r -${r}v${2 * r - a}a$r $r 0 0 1 $r -${r}z"

    private fun circ(x: Int, y: Int, r: Int) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 -${2 * r} 0z"

    private fun icone(vararg tracos: String) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        tracos.forEach {
            addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2.1f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()
}
