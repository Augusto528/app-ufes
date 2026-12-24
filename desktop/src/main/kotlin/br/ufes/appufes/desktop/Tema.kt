package br.ufes.appufes.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import br.ufes.appufes.ui.theme.Etiquetas
import br.ufes.appufes.ui.theme.FormasApp
import br.ufes.appufes.ui.theme.PaletaClara
import br.ufes.appufes.ui.theme.PaletaEscura
import br.ufes.appufes.ui.theme.escurecida
import br.ufes.appufes.ui.theme.tipografiaApp

// Os mesmos arquivos de app/src/main/res/font (copiados para os recursos do PC no build.gradle.kts).
private val Manrope = FontFamily(Font("font/manrope_700.ttf", FontWeight.Bold), Font("font/manrope_800.ttf", FontWeight.ExtraBold))
private val Inter = FontFamily(
    Font("font/inter_400.ttf", FontWeight.Normal), Font("font/inter_500.ttf", FontWeight.Medium),
    Font("font/inter_600.ttf", FontWeight.SemiBold), Font("font/inter_700.ttf", FontWeight.Bold),
)
private val Tipografia = tipografiaApp(Manrope, Inter, tituloDeTela = 44.0)

/** Tema dos widgets: sempre escuro, e sem mexer no claro/escuro escolhido para o app (Etiquetas é uma só). */
@Composable
fun TemaWidgets(conteudo: @Composable () -> Unit) = MaterialTheme(colorScheme = PaletaEscura, typography = Tipografia, shapes = FormasApp, content = conteudo)

/** Mesmo tema do celular (paleta, tipografia e formas vêm do mesmo arquivo), com o verde padrão como destaque. */
@Composable
fun TemaPc(claro: Boolean, conteudo: @Composable () -> Unit) {
    if (Etiquetas.claro != claro) Etiquetas.claro = claro
    val verde = Color(0xFF1ED760)
    val cores = if (claro) PaletaClara.copy(primary = verde.escurecida(), secondary = verde.escurecida(), primaryContainer = verde.copy(alpha = 0.25f))
    else PaletaEscura.copy(primary = verde, secondary = verde)
    MaterialTheme(colorScheme = cores, typography = Tipografia, shapes = FormasApp, content = conteudo)
}
