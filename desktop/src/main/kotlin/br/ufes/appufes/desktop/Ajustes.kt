package br.ufes.appufes.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.telas.CardApp
import br.ufes.appufes.ui.telas.IconeRedondo
import br.ufes.appufes.ui.telas.LinhaAtualizacoes
import br.ufes.appufes.ui.telas.Secao
import br.ufes.appufes.ui.telas.TituloGrupo
import br.ufes.appufes.ui.telas.TituloTela
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.theme.Etiquetas

/** Ajustes do PC: tema, Drive, importação e exportação; o que no celular fica na tela Ajustes. */
@Composable
fun Ajustes(banco: BancoPc, claro: Boolean, mudarTema: (Boolean) -> Unit, conectado: Boolean, drive: () -> Unit, widgets: () -> Unit, importar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 800.dp).fillMaxWidth().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TituloTela("Ajustes", "UFES ${System.getProperty("jpackage.app-version") ?: "dev"}-D")
        TituloGrupo("Sincronização e backup")
        Linha(if (conectado) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff, Etiquetas.verde, "Google Drive", if (conectado) "Sincronizando com o celular" else "Entre para sincronizar com o celular", drive)
        Linha(Icons.Outlined.FileOpen, Etiquetas.verde, "Importar", "Backup do celular, histórico escolar ou oferta (PDF)", importar)
        TituloGrupo("Aparência")
        Linha(if (claro) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, Etiquetas.rosa, "Tema ${if (claro) "claro" else "escuro"}", "Alterna entre claro e escuro", { mudarTema(!claro) }) {
            Switch(!claro, { mudarTema(!it) })
        }
        Linha(Icons.Outlined.Widgets, Etiquetas.roxo, "Widgets na área de trabalho", "Aulas, notas, faltas e calendários sempre à vista", widgets)
        TituloGrupo("Exportar")
        Secao("Exportar", "boletim em PDF e avaliações em .ics", Icons.Outlined.IosShare, Etiquetas.laranja) { PainelExportar(banco) }
        TituloGrupo("Aplicativo")
        LinhaAtualizacoes { Atualizacao.procurar() }
        Linha(Icons.Outlined.School, Etiquetas.azul, "Sobre", "Dados ficam só neste computador, em %APPDATA%\\UFES. Fechar a janela deixa o app na bandeja.", {})
    }
}

@Composable
private fun Linha(icone: ImageVector, cor: androidx.compose.ui.graphics.Color, titulo: String, texto: String, clique: () -> Unit, fim: (@Composable () -> Unit)? = null) {
    CardApp(Modifier.clickable(onClick = clique)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconeRedondo(icone, cor)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            fim?.invoke()
        }
    }
}
