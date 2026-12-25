package br.ufes.appufes.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.ufes.appufes.ui.telas.OrdemMaterias

/** Preferências do app (SharedPreferences "app"), observáveis pelas telas. */
object Ajustes {
    private const val PREFS = "app"

    /** % do limite de faltas a partir do qual a matéria pede atenção. */
    var alertaFaltasPct by mutableIntStateOf(80)
        private set

    /** IA aberta pelo botão principal da importação com IA. */
    var ia by mutableStateOf(Ia.GEMINI)
        private set

    enum class Ia(val rotulo: String, val pacote: String, val site: String) {
        GEMINI("Gemini", "com.google.android.apps.bard", "https://gemini.google.com/app"),
        CHATGPT("ChatGPT", "com.openai.chatgpt", "https://chatgpt.com/"),
    }

    enum class Tema(val rotulo: String) { ESCURO("Escuro"), CLARO("Claro"), SISTEMA("Igual ao sistema") }
    enum class Destaque(val rotulo: String, val cor: Long) {
        VERDE("Verde", 0xFF1ED760), AZUL("Azul", 0xFF2AD4FF), ROXO("Roxo", 0xFFA497FF), LARANJA("Laranja", 0xFFFF9F1C), ROSA("Rosa", 0xFFFF6FB1),
    }
    /** Marca da UFES mostrada nos Ajustes: o brasão e as assinaturas que o Manual de Identidade Visual da UFES recomenda. */
    enum class Marca(val rotulo: String) {
        BRASAO("Brasão"), BRASAO_PB("Brasão P&B"), LOGO("Logo UFES"), LOGO_PRETO("Logo preto"), LOGO_BRANCO("Logo branco"), NENHUMA("Nenhuma")
    }
    enum class Texto(val rotulo: String, val escala: Float) { PEQUENO("Pequeno", 0.9f), NORMAL("Normal", 1f), GRANDE("Grande", 1.15f) }

    var tema by mutableStateOf(Tema.ESCURO); private set
    var destaque by mutableStateOf(Destaque.VERDE); private set
    var marca by mutableStateOf(Marca.BRASAO); private set
    var texto by mutableStateOf(Texto.NORMAL); private set
    /** Rota da aba que abre primeiro. */
    var abaInicial by mutableStateOf("materias"); private set
    /** Blocos do painel de Matérias que aparecem. */
    var painelCr by mutableStateOf(true); private set
    var painelNumeros by mutableStateOf(true); private set
    var painelProvas by mutableStateOf(true); private set
    /** Ordem dos cards em Matérias; [notaCrescente] só vale para a ordem por nota. */
    var ordemMaterias by mutableStateOf(OrdemMaterias.PADRAO); private set
    var notaCrescente by mutableStateOf(false); private set
    var tutorialVisto by mutableStateOf(true); private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mudarTema(ctx: Context, v: Tema) { tema = v; prefs(ctx).edit().putString("tema", v.name).apply() }
    fun mudarDestaque(ctx: Context, v: Destaque) { destaque = v; prefs(ctx).edit().putString("destaque", v.name).apply() }
    fun mudarMarca(ctx: Context, v: Marca) { marca = v; prefs(ctx).edit().putString("marca", v.name).apply() }
    fun mudarTexto(ctx: Context, v: Texto) { texto = v; prefs(ctx).edit().putString("texto", v.name).apply() }
    fun mudarAbaInicial(ctx: Context, rota: String) { abaInicial = rota; prefs(ctx).edit().putString("aba_inicial", rota).apply() }
    fun mudarPainel(ctx: Context, cr: Boolean = painelCr, numeros: Boolean = painelNumeros, provas: Boolean = painelProvas) {
        painelCr = cr; painelNumeros = numeros; painelProvas = provas
        prefs(ctx).edit().putBoolean("painel_cr", cr).putBoolean("painel_numeros", numeros).putBoolean("painel_provas", provas).apply()
    }
    fun mudarOrdemMaterias(ctx: Context, ordem: OrdemMaterias, crescente: Boolean) {
        ordemMaterias = ordem; notaCrescente = crescente
        prefs(ctx).edit().putString("ordem_materias", ordem.name).putBoolean("nota_crescente", crescente).apply()
    }
    fun mudarTutorial(ctx: Context, visto: Boolean) { tutorialVisto = visto; prefs(ctx).edit().putBoolean("tutorial_visto", visto).apply() }

    /** Para o widget (fora da tela): lê direto das preferências, sem mexer no estado das telas. */
    fun temaSalvo(ctx: Context) = Tema.entries.firstOrNull { it.name == prefs(ctx).getString("tema", null) } ?: Tema.ESCURO
    fun destaqueSalvo(ctx: Context) = Destaque.entries.firstOrNull { it.name == prefs(ctx).getString("destaque", null) } ?: Destaque.VERDE

    fun carregar(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        tema = Tema.entries.firstOrNull { it.name == p.getString("tema", null) } ?: Tema.ESCURO
        destaque = Destaque.entries.firstOrNull { it.name == p.getString("destaque", null) } ?: Destaque.VERDE
        marca = Marca.entries.firstOrNull { it.name == p.getString("marca", null) } ?: Marca.BRASAO
        texto = Texto.entries.firstOrNull { it.name == p.getString("texto", null) } ?: Texto.NORMAL
        abaInicial = p.getString("aba_inicial", "materias") ?: "materias"
        painelCr = p.getBoolean("painel_cr", true); painelNumeros = p.getBoolean("painel_numeros", true); painelProvas = p.getBoolean("painel_provas", true)
        ordemMaterias = OrdemMaterias.de(p.getString("ordem_materias", null)); notaCrescente = p.getBoolean("nota_crescente", false)
        tutorialVisto = p.getBoolean("tutorial_visto", false)
        alertaFaltasPct = p.getInt("alerta_faltas_pct", 80)
        ia = Ia.entries.firstOrNull { it.name == p.getString("ia", null) } ?: Ia.GEMINI
    }

    fun mudarAlertaFaltas(ctx: Context, pct: Int) {
        alertaFaltasPct = pct
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("alerta_faltas_pct", pct).apply()
    }

    fun mudarIa(ctx: Context, nova: Ia) {
        ia = nova
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("ia", nova.name).apply()
    }
}
