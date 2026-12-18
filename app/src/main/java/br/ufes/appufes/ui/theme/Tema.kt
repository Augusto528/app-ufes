package br.ufes.appufes.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Paleta própria: fundo quase preto, superfícies neutras e um destaque verde vivo. */
private val Cores = darkColorScheme(
    primary = Color(0xFF2FD46B),
    onPrimary = Color(0xFF00210D),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFB8F5CC),
    secondary = Color(0xFF7FD8A0),
    onSecondary = Color(0xFF003919),
    secondaryContainer = Color(0xFF1B2E23),
    onSecondaryContainer = Color(0xFFCFEBD9),
    tertiary = Color(0xFFF5B83D),
    onTertiary = Color(0xFF2E1F00),
    tertiaryContainer = Color(0xFF4A3510),
    onTertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0000),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFF2F2F4),
    surface = Color(0xFF09090B),
    onSurface = Color(0xFFF2F2F4),
    surfaceVariant = Color(0xFF2A2A30),
    onSurfaceVariant = Color(0xFFA7A7B0),
    surfaceContainerLowest = Color(0xFF050506),
    surfaceContainerLow = Color(0xFF121214),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF202024),
    surfaceContainerHighest = Color(0xFF2A2A30),
    outline = Color(0xFF3A3A42),
    outlineVariant = Color(0xFF26262C),
)

/** Cores das etiquetas (linhas de formação e situações). */
object Etiquetas {
    val verde = Color(0xFF2FD46B)
    val amarelo = Color(0xFFF5B83D)
    val vermelho = Color(0xFFFF6B6B)
    val azul = Color(0xFF4FC3F7)
    val roxo = Color(0xFFB388FF)
    val rosa = Color(0xFFFF5C93)
    val laranja = Color(0xFFFF8A50)
}

/** Claro: mesmas cores de destaque, superfícies brancas e cinzas. */
private val CoresClaras = lightColorScheme(
    primary = Color(0xFF0F8A43), onPrimary = Color.White, primaryContainer = Color(0xFFC9F2D8), onPrimaryContainer = Color(0xFF00210D),
    tertiary = Color(0xFFB27800), error = Color(0xFFC62828),
    background = Color(0xFFF7F7F9), onBackground = Color(0xFF111114), surface = Color(0xFFF7F7F9), onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFE4E4EA), onSurfaceVariant = Color(0xFF55555F),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F1F4), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDEDF1), surfaceContainerHighest = Color(0xFFE4E4EA),
    outline = Color(0xFFC4C4CC), outlineVariant = Color(0xFFDDDDE3),
)

/** Escurece a cor de destaque para ler bem sobre fundo claro. */
private fun Color.escurecida() = Color(red * 0.62f, green * 0.62f, blue * 0.62f, alpha)

@Composable
fun TemaApp(conteudo: @Composable () -> Unit) {
    val base = Typography()
    val ajustes = br.ufes.appufes.ui.Ajustes
    val escuro = when (ajustes.tema) {
        br.ufes.appufes.ui.Ajustes.Tema.ESCURO -> true
        br.ufes.appufes.ui.Ajustes.Tema.CLARO -> false
        br.ufes.appufes.ui.Ajustes.Tema.SISTEMA -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val cor = Color(ajustes.destaque.cor)
    val cores = if (escuro) Cores.copy(primary = cor, secondary = cor)
    else CoresClaras.copy(primary = cor.escurecida(), secondary = cor.escurecida(), primaryContainer = cor.copy(alpha = 0.25f))
    val densidade = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(densidade.density, densidade.fontScale * ajustes.texto.escala),
    ) {
    MaterialTheme(
        colorScheme = cores,
        typography = base.copy(
            displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
            headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.25).sp),
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp),
        ),
        content = conteudo,
    )
    }
}
