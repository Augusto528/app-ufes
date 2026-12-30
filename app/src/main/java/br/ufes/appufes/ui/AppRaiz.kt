package br.ufes.appufes.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.ufes.appufes.AppUfes
import br.ufes.appufes.data.BancoApp
import br.ufes.appufes.ui.telas.TelaAjustes
import br.ufes.appufes.ui.telas.PedidoPlanejar
import br.ufes.appufes.ui.telas.AtividadesAndroid
import br.ufes.appufes.ui.telas.TelaSimular
import br.ufes.appufes.ui.telas.TelaDesempenho
import br.ufes.appufes.ui.telas.salvarBoletim
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import br.ufes.appufes.ui.telas.TelaCalendarios
import br.ufes.appufes.ui.telas.TelaCarga
import br.ufes.appufes.ui.telas.AvisoImportacao
import br.ufes.appufes.ui.telas.BackupRestaurado
import br.ufes.appufes.ui.telas.ResultadoImportacao
import br.ufes.appufes.ui.telas.importadorDeHistorico
import br.ufes.appufes.ui.telas.TelaDisciplina
import br.ufes.appufes.ui.telas.TelaFaltas
import br.ufes.appufes.ui.telas.TelaMatricula
import br.ufes.appufes.ui.telas.TelaEditarDisciplina
import br.ufes.appufes.ui.telas.TelaMaterias

@Composable
fun AppRaiz(app: AppUfes, atalho: String? = null, atalhoUsado: () -> Unit = {}) {
    val nav = rememberNavController()
    // Toque num widget: abre a tela dele.
    androidx.compose.runtime.LaunchedEffect(atalho) {
        atalho?.let(::destinoDoAtalho)?.let { nav.navigate(it) { launchSingleTop = true } }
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
    // Restaurar um backup reinicia o app: o resultado aparece aqui, depois de reabrir.
    var restaurado by remember { mutableStateOf(BackupRestaurado.foiAgora(app)) }
    if (restaurado) AvisoImportacao(ResultadoImportacao(true, "Os dados do backup já estão neste aparelho. Os anteriores ficaram guardados numa cópia no app.")) { restaurado = false }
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

    // Barra embaixo no celular; no tablet (janela larga e alta), as abas ficam na lateral.
    val tela = LocalConfiguration.current
    val lateral = tela.screenWidthDp >= 600 && tela.screenHeightDp >= 480
    val abaAtual = Destino.entries.firstOrNull { it.rota == rotaAtual }
    var maisAberto by remember { mutableStateOf(false) }
    fun irPara(d: Destino) = nav.navigate(d.rota) {
        popUpTo(Destino.MATERIAS.rota) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    if (maisAberto) FolhaAbas(abaAtual, { maisAberto = false }) { maisAberto = false; irPara(it) }
    Surface(Modifier.fillMaxSize()) { Row {
        if (lateral) TrilhoAbas(abaAtual, ::irPara) { maisAberto = true }
        Column(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).consumeWindowInsets(if (lateral) NavigationRailDefaults.windowInsets else NavigationBarDefaults.windowInsets)) {
                Telas(app, nav, ::irPara)
            }
            if (!lateral) BarraAbas(abaAtual, ::irPara) { maisAberto = true }
        }
    } }
}

@Composable
private fun Telas(app: AppUfes, nav: NavHostController, irPara: (Destino) -> Unit) {
    NavHost(nav, startDestination = Destino.entries.firstOrNull { it.rota == Ajustes.abaInicial }?.rota ?: Destino.MATERIAS.rota) {
        composable(Destino.MATERIAS.rota) {
            TelaMaterias(
                banco = app.banco,
                abrirDisciplina = { id -> nav.navigate("materia/$id") },
                novaDisciplina = { semestre -> nav.navigate("disciplina?id=0&semestre=$semestre") },
                sincronizado = app.sincronizador.ativo,
                abrir = { rota -> nav.navigate(rota) },
            )
        }
        composable(Destino.PLANEJAR.rota) { TelaMatricula(app.banco) }
        composable(Destino.CALENDARIOS.rota) { TelaCalendarios() }
        composable(Destino.CARGA.rota) {
            val importar = importadorDeHistorico(app.banco)
            TelaCarga(
                app.banco.disciplinas(), app.banco.historico(), app.banco.extras(), importar,
                abrirOptativas = { PedidoPlanejar.optativas = true; irPara(Destino.PLANEJAR) }, abrirAtividades = { irPara(Destino.ATIVIDADES) },
            )
        }
        composable(Destino.ATIVIDADES.rota) { AtividadesAndroid(app.banco) }
        composable(Destino.SIMULAR.rota) {
            val prefs = app.getSharedPreferences("metas", android.content.Context.MODE_PRIVATE)
            TelaSimular(app.banco.disciplinas(), app.banco.historico(), app.banco.extras(), prefs.getString("meta_cr", "").orEmpty()) { prefs.edit().putString("meta_cr", it).apply() }
        }
        composable(Destino.DESEMPENHO.rota) {
            val salvar = salvarBoletim(app.banco)
            TelaDesempenho(
                app.banco.semestres(), app.banco.disciplinas(), app.banco.avaliacoes(), app.banco.categorias(),
                boletim = { Button(salvar) { Text("Boletim (PDF)") } }, simular = { irPara(Destino.SIMULAR) },
                metas = br.ufes.appufes.ui.telas.MetasCr({ id -> app.getSharedPreferences("metas_cr", android.content.Context.MODE_PRIVATE).getString("s$id", "").orEmpty() },
                    { id, t -> app.getSharedPreferences("metas_cr", android.content.Context.MODE_PRIVATE).edit().putString("s$id", t).apply() }),
            )
        }
        composable(Destino.AJUSTES.rota) { TelaAjustes(app) }
        composable(Destino.FALTAS.rota) {
            val prefs = app.getSharedPreferences("feriados_auto", android.content.Context.MODE_PRIVATE)
            TelaFaltas(
                app.banco.semestres(), app.banco.disciplinas(), app.banco.frequencia(), Ajustes.alertaFaltasPct / 100.0,
                feriadosJaEntraram = { prefs.getBoolean(it, false) }, guardarFeriados = { prefs.edit().putBoolean(it, true).apply() },
            ) { id -> nav.navigate("materia/$id") }
        }
        composable("busca") { br.ufes.appufes.ui.telas.TelaBusca(app.banco, { id -> nav.navigate("materia/$id") }) { nav.popBackStack() } }
        composable(Destino.PROFESSORES.rota) {
            val prefs = app.getSharedPreferences("professores", android.content.Context.MODE_PRIVATE)
            br.ufes.appufes.ui.telas.TelaProfessores(
                app.banco.semestres(), app.banco.disciplinas(), app.banco.ofertas(), app.banco.professores(),
                prefs.getString("ordem", null), { prefs.edit().putString("ordem", it).apply() },
                escreverNoGmail = { br.ufes.appufes.ui.telas.escreverNoGmail(app, it) }, exportar = br.ufes.appufes.ui.telas.salvarProfessores(),
            )
        }
        composable(Destino.LINKS.rota) { br.ufes.appufes.ui.telas.TelaLinks { nav.popBackStack() } }
        composable(Destino.ESTUDO.rota) { br.ufes.appufes.ui.telas.TelaEstudo(app.banco) { nav.popBackStack() } }
        composable("lancar") { br.ufes.appufes.ui.telas.TelaLancarNotas(app.banco, { id -> nav.navigate("materia/$id") }) { nav.popBackStack() } }
        composable(Destino.ANEXOS.rota) { br.ufes.appufes.ui.telas.TelaAnexos(app.banco) { nav.popBackStack() } }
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
