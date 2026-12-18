package br.ufes.appufes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun TemaApp(conteudo: @Composable () -> Unit) {
    val ajustes = br.ufes.appufes.ui.Ajustes
    val escuro = when (ajustes.tema) {
        br.ufes.appufes.ui.Ajustes.Tema.ESCURO -> true
        br.ufes.appufes.ui.Ajustes.Tema.CLARO -> false
        br.ufes.appufes.ui.Ajustes.Tema.SISTEMA -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val cor = Color(ajustes.destaque.cor)
    val cores = if (escuro) PaletaEscura.copy(primary = cor, secondary = cor)
    else PaletaClara.copy(primary = cor.escurecida(), secondary = cor.escurecida(), primaryContainer = cor.copy(alpha = 0.25f))
    val densidade = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(densidade.density, densidade.fontScale * ajustes.texto.escala),
    ) {
    MaterialTheme(
        colorScheme = cores,
        typography = tipografiaApp(),
        shapes = FormasApp,
        content = conteudo,
    )
    }
}
