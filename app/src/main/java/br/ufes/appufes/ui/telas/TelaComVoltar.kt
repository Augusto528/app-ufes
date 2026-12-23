package br.ufes.appufes.ui.telas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.ufes.appufes.dominio.LinksUfes

/** Tela aberta por cima de uma aba: título, botão de voltar redondo e o fundo do app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaComVoltar(titulo: String, voltar: () -> Unit, acoes: @Composable RowScope.() -> Unit = {}, flutuante: @Composable () -> Unit = {}, conteudo: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        Modifier.fundoTela(MaterialTheme.colorScheme.primary), containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text(titulo, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { Box(Modifier.padding(start = 12.dp)) { BotaoIcone(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar", 40, clique = voltar) } },
                actions = { Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { acoes() } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
            )
        },
        floatingActionButton = flutuante, floatingActionButtonPosition = FabPosition.Center,
    ) { conteudo(it) }
}

/** Botão que flutua no canto da tela: verde para a ação principal, cinza para a outra. */
@Composable
fun BotaoFlutuante(icone: ImageVector, texto: String, principal: Boolean = true, clique: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ExtendedFloatingActionButton(
        clique, containerColor = if (principal) c.primary else c.surfaceContainerHighest, contentColor = if (principal) c.onPrimary else c.onSurface, shape = RoundedCornerShape(16.dp),
    ) { Icon(icone, null); Text(texto, Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold) }
}

/** Atalhos para os sites da UFES; abrem no navegador do aparelho. */
@Composable
fun TelaLinks(voltar: () -> Unit) {
    val abrir = LocalUriHandler.current
    TelaComVoltar("Links da UFES", voltar) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).wrapContentWidth().widthIn(max = 1040.dp).fillMaxWidth(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(LinksUfes.todos, key = { it.url }) { l ->
                CardApp(Modifier.clickable { runCatching { abrir.openUri(l.url) } }) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(l.nome, style = MaterialTheme.typography.titleMedium)
                        Text(l.descricao, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Folga() }
        }
    }
}
