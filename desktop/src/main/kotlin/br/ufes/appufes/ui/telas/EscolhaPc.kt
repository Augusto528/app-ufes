package br.ufes.appufes.ui.telas

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

/** Mesma `Escolha` do celular (que mora na TelaDisciplina), para os diálogos de Frequencia.kt compilarem no PC. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Escolha(rotulo: String, atual: String, opcoes: List<String>, escolher: (Int) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = aberto, onExpandedChange = { aberto = it }) {
        OutlinedTextField(
            value = atual, onValueChange = {}, readOnly = true, label = { Text(rotulo) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(aberto) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEachIndexed { i, o -> DropdownMenuItem(text = { Text(o) }, onClick = { escolher(i); aberto = false }) }
        }
    }
}

/** Mesmo `CampoDecimal` do celular. */
@Composable
fun CampoDecimal(rotulo: String, valor: String, mudar: (String) -> Unit, erro: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = valor, onValueChange = mudar, label = { Text(rotulo) }, isError = erro, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
    )
}

fun crTexto(v: java.math.BigDecimal?) = v?.setScale(2, java.math.RoundingMode.DOWN)?.toPlainString()?.replace('.', ',') ?: "—"

fun tentativaCr(d: br.ufes.appufes.data.Disciplina): br.ufes.appufes.dominio.MotorCR.Tentativa? =
    if (d.contaNoCr && (d.notaFinal != null || d.situacao == br.ufes.appufes.data.SituacaoDisciplina.REPROVADO_FALTA))
        br.ufes.appufes.dominio.MotorCR.Tentativa(d.notaFinal ?: java.math.BigDecimal.ZERO, d.creditos) else null
