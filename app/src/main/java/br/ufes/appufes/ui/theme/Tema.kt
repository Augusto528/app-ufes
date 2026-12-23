package br.ufes.appufes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import br.ufes.appufes.R

private val Manrope = FontFamily(Font(R.font.manrope_700, FontWeight.Bold), Font(R.font.manrope_800, FontWeight.ExtraBold))
private val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal), Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold), Font(R.font.inter_700, FontWeight.Bold),
)
private val Tipografia = tipografiaApp(Manrope, Inter)

@Composable
fun TemaApp(conteudo: @Composable () -> Unit) {
    val ajustes = br.ufes.appufes.ui.Ajustes
    val escuro = when (ajustes.tema) {
        br.ufes.appufes.ui.Ajustes.Tema.ESCURO -> true
        br.ufes.appufes.ui.Ajustes.Tema.CLARO -> false
        br.ufes.appufes.ui.Ajustes.Tema.SISTEMA -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    if (Etiquetas.claro == escuro) Etiquetas.claro = !escuro // antes de qualquer tela ler as cores
    val cor = Color(ajustes.destaque.cor)
    val cores = if (escuro) PaletaEscura.copy(primary = cor, secondary = cor)
    else PaletaClara.copy(primary = cor.escurecida(), secondary = cor.escurecida(), primaryContainer = cor.copy(alpha = 0.25f))
    val densidade = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(densidade.density, densidade.fontScale * ajustes.texto.escala),
    ) {
    MaterialTheme(
        colorScheme = cores,
        typography = Tipografia,
        shapes = FormasApp,
        content = conteudo,
    )
    }
}
