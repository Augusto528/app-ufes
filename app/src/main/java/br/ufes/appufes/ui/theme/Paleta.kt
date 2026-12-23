package br.ufes.appufes.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Identidade visual do app, em Compose puro: o celular (TemaApp) e o PC (módulo desktop copia este arquivo) usam a mesma.

/** Paleta própria: fundo quase preto, superfícies em degraus e um destaque verde vivo. */
val PaletaEscura = darkColorScheme(
    primary = Color(0xFF1ED760),
    onPrimary = Color(0xFF06130B),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFB8F5CC),
    secondary = Color(0xFF7FD8A0),
    onSecondary = Color(0xFF06130B),
    secondaryContainer = Color(0xFF1B3A28),
    onSecondaryContainer = Color(0xFFCFEBD9),
    tertiary = Color(0xFFFFB020),
    onTertiary = Color(0xFF2E1F00),
    tertiaryContainer = Color(0xFF4A3510),
    onTertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFFF4D6A),
    onError = Color(0xFF3B0010),
    errorContainer = Color(0xFF5C1A28),
    onErrorContainer = Color(0xFFFFDADF),
    background = Color(0xFF151519),
    onBackground = Color(0xFFF3F3F6),
    surface = Color(0xFF151519),
    onSurface = Color(0xFFF3F3F6),
    surfaceVariant = Color(0xFF30303A),
    onSurfaceVariant = Color(0xFF9898A6),
    surfaceContainerLowest = Color(0xFF0C0C0F),
    surfaceContainerLow = Color(0xFF121216),
    surfaceContainer = Color(0xFF1D1D23),
    surfaceContainerHigh = Color(0xFF26262E),
    surfaceContainerHighest = Color(0xFF30303A),
    outline = Color(0xFF3F3F4A),
    outlineVariant = Color(0xFF2A2A33),
)

/** Cores das etiquetas (linhas de formação, situações, matérias). No tema claro usam um tom mais escuro, para dar leitura. */
object Etiquetas {
    /** Ligado pelo tema (TemaApp no celular, TemaPc no computador). */
    var claro by mutableStateOf(false)
    val verde get() = if (claro) Color(0xFF0B8A3C) else Color(0xFF1ED760)
    val amarelo get() = if (claro) Color(0xFF9A6200) else Color(0xFFFFB020)
    val vermelho get() = if (claro) Color(0xFFCF2242) else Color(0xFFFF4D6A)
    val azul get() = if (claro) Color(0xFF0B7DA0) else Color(0xFF2AD4FF)
    val roxo get() = if (claro) Color(0xFF5B48D6) else Color(0xFFA497FF)
    val rosa get() = if (claro) Color(0xFFC22C77) else Color(0xFFFF6FB1)
    val laranja get() = if (claro) Color(0xFFA85F00) else Color(0xFFFF9F1C)

    /** Cor de cada matéria (grade, faltas e cards): sempre nesta ordem. */
    val materias get() = listOf(verde, azul, roxo, laranja, rosa, amarelo)
}

/** Claro: mesmas cores de destaque, superfícies brancas e cinzas. */
val PaletaClara = lightColorScheme(
    primary = Color(0xFF0B8A3C), onPrimary = Color.White, primaryContainer = Color(0xFFC9F2D8), onPrimaryContainer = Color(0xFF00210D),
    secondaryContainer = Color(0xFFCFE9D8), onSecondaryContainer = Color(0xFF0B3D1F),
    tertiary = Color(0xFF9A6200), error = Color(0xFFCF2242),
    background = Color(0xFFFBFBFD), onBackground = Color(0xFF15151B), surface = Color(0xFFFBFBFD), onSurface = Color(0xFF15151B),
    surfaceVariant = Color(0xFFE4E4EC), onSurfaceVariant = Color(0xFF62626F),
    surfaceContainerLowest = Color(0xFFEDEDF2), surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F0F5), surfaceContainerHighest = Color(0xFFE4E4EC),
    outline = Color(0xFFC4C4CC), outlineVariant = Color(0xFFE0E0E8),
)

/** Escurece a cor de destaque para ler bem sobre fundo claro. */
fun Color.escurecida() = Color(red * 0.62f, green * 0.62f, blue * 0.62f, alpha)


/** [titulos] = Manrope (títulos e números); [texto] = Inter. Cada plataforma carrega os arquivos do seu jeito; no PC o título da tela é maior. */
fun tipografiaApp(titulos: FontFamily, texto: FontFamily, tituloDeTela: Double = 30.0): Typography {
    fun titulo(tam: Double, linha: Double, peso: FontWeight, espaco: Double = 0.0) =
        TextStyle(fontFamily = titulos, fontWeight = peso, fontSize = tam.sp, lineHeight = linha.sp, letterSpacing = espaco.em)
    fun corpo(tam: Double, linha: Double, peso: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = texto, fontWeight = peso, fontSize = tam.sp, lineHeight = linha.sp)
    val forte = FontWeight.ExtraBold
    return Typography(
        displayLarge = titulo(56.0, 58.0, forte, -0.03), displayMedium = titulo(48.0, 50.0, forte, -0.03), displaySmall = titulo(44.0, 47.0, forte, -0.03),
        headlineLarge = titulo(tituloDeTela, tituloDeTela * 1.12, forte, -0.02), headlineMedium = titulo(26.0, 30.0, forte, -0.02), headlineSmall = titulo(22.0, 26.0, forte, -0.01),
        titleLarge = titulo(18.0, 23.0, forte, -0.01), titleMedium = titulo(16.0, 21.0, FontWeight.Bold), titleSmall = titulo(15.0, 19.5, FontWeight.Bold),
        bodyLarge = corpo(15.0, 22.0), bodyMedium = corpo(14.0, 20.0), bodySmall = corpo(13.0, 18.5),
        labelLarge = corpo(14.0, 19.0, FontWeight.SemiBold), labelMedium = corpo(12.5, 17.0, FontWeight.Medium), labelSmall = corpo(11.5, 15.5, FontWeight.Medium),
    )
}

val FormasApp = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(14.dp), extraLarge = RoundedCornerShape(18.dp),
)
