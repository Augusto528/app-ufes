package br.ufes.appufes.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.ui.telas.TelaAjustes
import br.ufes.appufes.ui.telas.TelaDisciplina
import br.ufes.appufes.ui.telas.TelaFaltas
import br.ufes.appufes.ui.telas.TelaCurso
import br.ufes.appufes.ui.telas.TelaMatricula
import br.ufes.appufes.ui.telas.TelaEditarDisciplina
import br.ufes.appufes.ui.telas.TelaMaterias

private enum class Destino(val rota: String, val rotulo: String) {
    MATERIAS("materias", "Matérias"),
    FALTAS("faltas", "Faltas"),
    OPTATIVAS("optativas", "Matrícula"), // rota antiga mantida: é a aba inicial salva nos Ajustes
    CURSO("curso", "Curso"),
    AJUSTES("ajustes", "Ajustes"),
}

@Composable
fun AppRaiz(app: AppUfes, atalho: String? = null, atalhoUsado: () -> Unit = {}) {
    val nav = rememberNavController()
    // Atalhos do widget: "faltas" abre a aba Faltas; "lancar" abre Lançar notas.
    androidx.compose.runtime.LaunchedEffect(atalho) {
        when (atalho) {
            "faltas" -> nav.navigate(Destino.FALTAS.rota) { launchSingleTop = true }
            "lancar" -> nav.navigate("lancar") { launchSingleTop = true }
        }
        if (atalho != null) atalhoUsado()
    }
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route
    SyncUi.Dialogos(app)
    Atualizacao.Dialogo(app)
    var recuperado by remember { app.banco; mutableStateOf(BancoApp.avisoDeRecuperacao(app)) }
    if (recuperado != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { recuperado = null },
        title = { androidx.compose.material3.Text("Dados antigos não abriram") },
        text = { androidx.compose.material3.Text("Seus dados de uma versão antiga não puderam ser abertos nesta versão. Guardei uma cópia deles no aparelho e o app começou vazio, sem travar. A sincronização com o Drive foi desligada para não apagar sua cópia de lá. Fale com o Augusto antes de reativar.") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { recuperado = null }) { androidx.compose.material3.Text("OK") } },
    )
    // Primeira abertura: escolher o curso (baixa só ele) e depois o tutorial. Quem já usava o app fica com a Engenharia Elétrica.
    var inicioOk by remember {
        val c = br.ufes.appufes.data.Cursos
        // Quem já tem dados (veio de versão antiga) não passa pela boas-vindas: o "Já uso em outro aparelho" confundia.
        mutableStateOf(c.boasVindasFeita(app) || ((Ajustes.tutorialVisto || app.backup.temDados()) && run { c.marcarPadrao(app); c.marcarBoasVindas(app); true }))
    }
    if (!inicioOk) BoasVindas(app) { Ajustes.mudarTutorial(app, true); inicioOk = true }
    else if (!Ajustes.tutorialVisto) Tutorial { Ajustes.mudarTutorial(app, true) }
    // Android 13+: permissão para os lembretes de avaliação (pede uma vez).
    val pedirNotificacao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val prefs = app.getSharedPreferences("lembretes", android.content.Context.MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("pediu_permissao", false)) {
            prefs.edit().putBoolean("pediu_permissao", true).apply()
            pedirNotificacao.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Destino.entries.forEach { d ->
                item(
                    selected = rotaAtual == d.rota,
                    onClick = {
                        nav.navigate(d.rota) {
                            popUpTo(Destino.MATERIAS.rota) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = {
                        Icon(
                            when (d) {
                                Destino.MATERIAS -> Icons.Outlined.GridView
                                Destino.FALTAS -> Icons.Outlined.EventAvailable
                                Destino.OPTATIVAS -> Icons.Outlined.EditCalendar
                                Destino.CURSO -> Icons.Outlined.School
                                Destino.AJUSTES -> Icons.Outlined.Tune
                            },
                            contentDescription = null,
                        )
                    },
                    label = { Text(d.rotulo) },
                )
            }
        },
    ) {
        NavHost(nav, startDestination = Destino.entries.firstOrNull { it.rota == Ajustes.abaInicial }?.rota ?: Destino.MATERIAS.rota) {
            composable(Destino.MATERIAS.rota) {
                TelaMaterias(
                    banco = app.banco,
                    abrirDisciplina = { id -> nav.navigate("materia/$id") },
                    novaDisciplina = { semestre -> nav.navigate("disciplina?id=0&semestre=$semestre") },
                    abrir = { rota -> nav.navigate(rota) },
                )
            }
            composable(Destino.OPTATIVAS.rota) { TelaMatricula(app.banco) }
            composable(Destino.CURSO.rota) { TelaCurso(app.banco) }
            composable(Destino.AJUSTES.rota) { TelaAjustes(app) }
            composable(Destino.FALTAS.rota) { TelaFaltas(app.banco, abrirDisciplina = { id -> nav.navigate("materia/$id") }) }
            composable("busca") { br.ufes.appufes.ui.telas.TelaBusca(app.banco, { id -> nav.navigate("materia/$id") }) { nav.popBackStack() } }
            composable("links") { br.ufes.appufes.ui.telas.TelaLinks { nav.popBackStack() } }
            composable("estudo") { br.ufes.appufes.ui.telas.TelaEstudo(app.banco) { nav.popBackStack() } }
            composable("lancar") { br.ufes.appufes.ui.telas.TelaLancarNotas(app.banco, { id -> nav.navigate("materia/$id") }) { nav.popBackStack() } }
            composable("anexos") { br.ufes.appufes.ui.telas.TelaAnexos(app.banco) { nav.popBackStack() } }
            composable("materia/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments!!.getLong("id")
                TelaDisciplina(
                    banco = app.banco,
                    id = id,
                    editar = { nav.navigate("disciplina?id=$id&semestre=0") },
                    voltar = { nav.popBackStack() },
                )
            }
            composable(
                "disciplina?id={id}&semestre={semestre}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("semestre") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { e ->
                TelaEditarDisciplina(
                    banco = app.banco,
                    id = e.arguments!!.getLong("id"),
                    semestreId = e.arguments!!.getLong("semestre"),
                    voltar = { nav.popBackStack() },
                    aposExcluir = { nav.popBackStack(Destino.MATERIAS.rota, inclusive = false) },
                )
            }
        }
    }
}
