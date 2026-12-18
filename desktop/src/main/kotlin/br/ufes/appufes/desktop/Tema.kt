package br.ufes.appufes.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import br.ufes.appufes.ui.theme.FormasApp
import br.ufes.appufes.ui.theme.PaletaClara
import br.ufes.appufes.ui.theme.PaletaEscura
import br.ufes.appufes.ui.theme.escurecida
import br.ufes.appufes.ui.theme.tipografiaApp

/** Mesmo tema do celular (paleta, tipografia e formas vêm do mesmo arquivo), com o verde padrão como destaque. */
@Composable
fun TemaPc(claro: Boolean, conteudo: @Composable () -> Unit) {
    val verde = Color(0xFF2FD46B)
    val cores = if (claro) PaletaClara.copy(primary = verde.escurecida(), secondary = verde.escurecida(), primaryContainer = verde.copy(alpha = 0.25f))
    else PaletaEscura.copy(primary = verde, secondary = verde)
    MaterialTheme(colorScheme = cores, typography = tipografiaApp(), shapes = FormasApp, content = conteudo)
}
