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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.ufes.appufes.ui.telas.CabecalhoTela
import br.ufes.appufes.ui.telas.fundoTela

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
