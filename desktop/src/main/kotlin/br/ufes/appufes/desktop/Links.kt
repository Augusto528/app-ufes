package br.ufes.appufes.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import br.ufes.appufes.dominio.LinksUfes

/** Atalhos para os sites da UFES; abrem no navegador padrão. */
@Composable
fun Links() {
    val abrir = LocalUriHandler.current
    LazyColumn(Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 1000.dp).fillMaxWidth(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Links da UFES", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(bottom = 8.dp)) }
        items(LinksUfes.todos, key = { it.url }) { l ->
            Card(Modifier.fillMaxWidth().clickable { runCatching { abrir.openUri(l.url) } }) {
                Column(Modifier.padding(16.dp)) {
                    Text(l.nome, style = MaterialTheme.typography.titleMedium)
                    Text(l.descricao, style = MaterialTheme.typography.bodyMedium)
                    Text(l.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
