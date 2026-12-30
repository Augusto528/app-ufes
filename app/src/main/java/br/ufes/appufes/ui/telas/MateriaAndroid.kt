package br.ufes.appufes.ui.telas

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import br.ufes.appufes.data.Agenda
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.ui.Ajustes
import br.ufes.appufes.ui.WidgetResumo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tela da matéria no Android: a tela comum com anexos, importação do plano de ensino e o alerta escolhido em Ajustes. */
@Composable
fun TelaDisciplina(banco: BancoApp, id: Long, editar: () -> Unit, voltar: () -> Unit) {
    val ctx = LocalContext.current
    val dados = remember(banco) {
        DadosMateria(banco.disciplinas(), banco.semestres(), banco.avaliacoes(), banco.categorias(), banco.frequencia(), banco.planos(), banco.extras())
    }
    val prefs = remember { ctx.getSharedPreferences("materia", Context.MODE_PRIVATE) }
    TelaDaMateria(
        dados, id, Ajustes.alertaFaltasPct / 100.0, editar, voltar, anexos = { AnexosDaMateria(banco, it.id) },
        porTipo = prefs.getBoolean("avaliacoes_por_tipo", false), guardarPorTipo = { prefs.edit().putBoolean("avaliacoes_por_tipo", it).apply() },
        menu = { d ->
            val plano = importadorDePlano(banco, d)
            val boletim = salvarBoletimMateria(banco, d.id, d.nome)
            listOf("Importar plano de ensino (PDF)" to { plano.lerPdf() }, "Importar plano com IA (ChatGPT)" to { plano.comIa() }, "Boletim da matéria (PDF)" to boletim)
        },
        // A data vale para o app todo: agenda e widget são refeitos já, sem esperar sair do app.
        dataMudou = {
            withContext(Dispatchers.IO) {
                Agenda.marcarMudanca(ctx)
                runCatching { Agenda.atualizarSePreciso(ctx, banco) }
                runCatching { WidgetResumo.atualizarTodos(ctx) }
            }
        },
    )
}
