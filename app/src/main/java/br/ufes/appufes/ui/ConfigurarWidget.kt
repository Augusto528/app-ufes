package br.ufes.appufes.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import br.ufes.appufes.dominio.ResumoWidget
import br.ufes.appufes.ui.theme.TemaApp
import kotlinx.coroutines.launch

/** O que cada widget mostra. Prefs "widget": "itens" = padrão (Ajustes), "itens_<id>" = de um widget. */
object ConfigWidget {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("widget", Context.MODE_PRIVATE)
    fun padrao(ctx: Context) = ResumoWidget.ler(prefs(ctx).getString("itens", null))
    fun doWidget(ctx: Context, id: Int) = prefs(ctx).getString("itens_$id", null)?.let(ResumoWidget::ler) ?: padrao(ctx)
    fun salvar(ctx: Context, id: Int, itens: Set<ResumoWidget.Item>) = prefs(ctx).edit().putString("itens_$id", ResumoWidget.gravar(itens)).apply()
    fun esquecer(ctx: Context, ids: IntArray) = prefs(ctx).edit().apply { ids.forEach { remove("itens_$it") } }.apply()

    /** Muda o padrão e todos os widgets já colocados (Ajustes). */
    fun salvarParaTodos(ctx: Context, itens: Set<ResumoWidget.Item>) =
        prefs(ctx).edit().clear().putString("itens", ResumoWidget.gravar(itens)).apply()
}

@Composable
fun EscolhaItensWidget(itens: Set<ResumoWidget.Item>, mudar: (Set<ResumoWidget.Item>) -> Unit) {
    Column {
        ResumoWidget.Item.entries.forEach { i ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = i in itens, onCheckedChange = { marcado ->
                    val novo = if (marcado) itens + i else itens - i
                    if (novo.isNotEmpty()) mudar(novo) // pelo menos um item
                })
                Text(i.rotulo)
            }
        }
    }
}

/** Abre quando o widget é colocado na tela inicial (e ao reconfigurar, no Android 12+). */
class ConfigurarWidget : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        setContent {
            TemaApp {
                Surface(Modifier.fillMaxSize()) {
                    var itens by remember { mutableStateOf(ConfigWidget.doWidget(this, id)) }
                    Column(Modifier.safeDrawingPadding().padding(24.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("O que o widget mostra", style = MaterialTheme.typography.titleLarge)
                        EscolhaItensWidget(itens) { itens = it }
                        Text("Dá para mudar depois em Ajustes › Widget.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = {
                            ConfigWidget.salvar(this@ConfigurarWidget, id, itens)
                            lifecycleScope.launch {
                                WidgetResumo.atualizarTodos(this@ConfigurarWidget)
                                setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                finish()
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Colocar widget") }
                    }
                }
            }
        }
    }
}
