package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.telas.BotaoNeutro
import br.ufes.appufes.ui.telas.CabecalhoTela
import br.ufes.appufes.ui.telas.DatasUfes
import br.ufes.appufes.ui.telas.CardProgressoCurso
import br.ufes.appufes.ui.telas.fundoTela
import br.ufes.appufes.ui.telas.situacaoNaMatriz

/** Datas do calendário acadêmico (as mesmas do celular). */
@Composable
fun TelaCalendarios() {
    var tudo by remember { mutableStateOf(false) }
    Pagina {
        item { CabecalhoTela("Calendários", "Calendário acadêmico da UFES") { BotaoNeutro({ tudo = !tudo }) { Text(if (tudo) "Ver menos" else "Ver tudo") } } }
        item { DatasUfes(tudo) }
    }
}

/** Meta de CR para os próximos créditos. */
@Composable
fun TelaSimular(banco: BancoPc) = Pagina {
    item { CabecalhoTela("Próximo semestre", "Simulação") }
    item { PainelMetaCr(banco, 0) }
}

/** Evolução do CR e aproveitamento por tipo de avaliação. */
@Composable
fun TelaDesempenho(banco: BancoPc) = Pagina {
    item { CabecalhoTela("Desempenho", "Seu histórico") }
    item { PainelDesempenho(banco) }
}

@Composable
private fun Pagina(conteudo: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().fundoTela(MaterialTheme.colorScheme.primary).wrapContentWidth().widthIn(max = 1100.dp).fillMaxWidth(),
    contentPadding = PaddingValues(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = conteudo,
)

/** Carga horária: progresso do curso pela matriz. */
@Composable
fun CargaHoraria(banco: BancoPc) {
    val minhas by remember(banco) { banco.disciplinas().observarTodas() }.collectAsState(initial = emptyList())
    val marcadas by remember(banco) { banco.historico().concluidas() }.collectAsState(initial = emptyList())
    val (concluidas, cursando) = situacaoNaMatriz(minhas, marcadas)
    Pagina {
        item { CabecalhoTela("Carga horária", "Integralização do curso") }
        item { CardProgressoCurso(concluidas, cursando) }
    }
}
