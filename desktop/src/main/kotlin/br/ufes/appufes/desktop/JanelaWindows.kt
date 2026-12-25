package br.ufes.appufes.desktop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sun.jna.CallbackReference
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window

/**
 * O que o app precisa do Windows e o Java não oferece: a cor da barra de título e, nos widgets, ficar atrás das outras janelas,
 * continuar na tela com Win+D, o fundo de vidro e abrir junto com o Windows. Nos outros sistemas nada disso roda.
 */
object JanelaWindows {
    val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")

    private interface Dwm : StdCallLibrary {
        fun DwmSetWindowAttribute(janela: WinDef.HWND, atributo: Int, valor: IntByReference, tamanho: Int): Int
        fun DwmExtendFrameIntoClientArea(janela: WinDef.HWND, margens: Pointer): Int
    }

    private val dwm by lazy { Native.load("dwmapi", Dwm::class.java) }
    private val FUNDO = WinDef.HWND(Pointer.createConstant(1)) // HWND_BOTTOM
    private const val NAO_ATIVAR = 0x08000000 // WS_EX_NOACTIVATE
    private const val DONO = -8 // GWLP_HWNDPARENT
    private const val SEM_ORDEM = 0x4 // SWP_NOZORDER
    private const val POSICAO_MUDANDO = 0x46 // WM_WINDOWPOSCHANGING
    private const val DESTRUIDA = 0x82 // WM_NCDESTROY

    /** O Windows guarda só o endereço destas funções: se o Java as jogasse fora, a janela quebraria. */
    private val funcoes = mutableMapOf<Long, WinUser.WindowProc>()

    fun endereco(w: Window): WinDef.HWND = WinDef.HWND(Native.getWindowPointer(w))
    fun existe(h: WinDef.HWND) = User32.INSTANCE.IsWindow(h)

    /** A área de trabalho. É a dona dos widgets: por isso o Win+D, que esconde as janelas dos programas, não os esconde. */
    private fun areaDeTrabalho(): WinDef.HWND? = User32.INSTANCE.FindWindow("Progman", null)

    /** Prende a janela na área de trabalho, atrás das outras. */
    fun prender(w: Window) {
        val h = endereco(w)
        areaDeTrabalho()?.let { User32.INSTANCE.SetWindowLongPtr(h, DONO, it.pointer) }
        // Nunca vira a janela ativa (ativar é o único caminho que põe uma janela na frente sem passar por manterNoFundo).
        User32.INSTANCE.SetWindowLong(h, WinUser.GWL_EXSTYLE, User32.INSTANCE.GetWindowLong(h, WinUser.GWL_EXSTYLE) or NAO_ATIVAR)
        manterNoFundo(h)
        User32.INSTANCE.SetWindowPos(h, FUNDO, 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or WinUser.SWP_NOACTIVATE)
    }

    /** Toda vez que algo tenta pôr a janela na frente (um clique, por exemplo), a ordem é trocada por "no fundo". */
    private fun manterNoFundo(h: WinDef.HWND) {
        val chave = Pointer.nativeValue(h.pointer)
        val anterior = User32.INSTANCE.GetWindowLongPtr(h, WinUser.GWL_WNDPROC).toPointer()
        val nova = WinUser.WindowProc { janela, mensagem, w, l ->
            if (mensagem == POSICAO_MUDANDO) Pointer(l.toLong()).let { p ->
                // WINDOWPOS: janela, "depois de qual", x, y, largura, altura, opções.
                val ponteiro = Native.POINTER_SIZE.toLong()
                if (p.getInt(2 * ponteiro + 16) and SEM_ORDEM == 0) p.setPointer(ponteiro, FUNDO.pointer)
            }
            if (mensagem == DESTRUIDA) User32.INSTANCE.SetWindowLongPtr(janela, WinUser.GWL_WNDPROC, anterior)
            User32.INSTANCE.CallWindowProc(anterior, janela, mensagem, w, l)
        }
        funcoes[chave] = nova
        User32.INSTANCE.SetWindowLongPtr(h, WinUser.GWL_WNDPROC, CallbackReference.getFunctionPointer(nova))
    }

    private fun atributo(h: WinDef.HWND, qual: Int, valor: Int) = dwm.DwmSetWindowAttribute(h, qual, IntByReference(valor), 4) == 0

    /**
     * Barra de título no modo claro ou escuro do app. No Windows 11 ela ganha a cor exata do fundo da janela;
     * no Windows 10, que não aceita cor, fica o claro ou o escuro do próprio Windows. Devolve se a cor exata valeu.
     */
    fun barraDeTitulo(w: Window, claro: Boolean, fundo: Color, texto: Color): Boolean = runCatching {
        val h = endereco(w)
        atributo(h, 20, if (claro) 0 else 1) // tema escuro (também muda os botões de minimizar e fechar)
        val pintou = atributo(h, 35, corDoWindows(fundo)) && atributo(h, 36, corDoWindows(texto))
        // Sem isto, o Windows 10 só redesenha a barra quando a janela perde o foco.
        User32.INSTANCE.SetWindowPos(h, null, 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or SEM_ORDEM or WinUser.SWP_NOACTIVATE or WinUser.SWP_FRAMECHANGED)
        pintou
    }.getOrDefault(false)

    private const val MOLDURA = WinUser.WS_CAPTION or WinUser.WS_THICKFRAME or WinUser.WS_SYSMENU or WinUser.WS_MINIMIZEBOX or WinUser.WS_MAXIMIZEBOX

    /** Como cada janela em tela cheia estava antes: moldura, lugar, tamanho e se estava maximizada. */
    private val antesDaTelaCheia = mutableMapOf<Window, Pair<Int, WinUser.WINDOWPLACEMENT>>()

    /** Tela cheia: tira a barra de título e as bordas e cobre o monitor inteiro, inclusive a barra de tarefas. */
    fun telaCheia(w: Window, sim: Boolean) {
        if (sim == w in antesDaTelaCheia) return
        val u = User32.INSTANCE
        val h = endereco(w)
        val estilo = u.GetWindowLong(h, WinUser.GWL_STYLE)
        if (sim) {
            val lugar = WinUser.WINDOWPLACEMENT()
            val monitor = WinUser.MONITORINFO()
            if (!u.GetWindowPlacement(h, lugar).booleanValue()) return
            if (!u.GetMonitorInfo(u.MonitorFromWindow(h, WinUser.MONITOR_DEFAULTTONEAREST), monitor).booleanValue()) return
            antesDaTelaCheia[w] = (estilo and MOLDURA) to lugar
            // Sem a marca de maximizada: com ela, o Windows não maximizaria de novo na volta.
            u.SetWindowLong(h, WinUser.GWL_STYLE, estilo and (MOLDURA or WinUser.WS_MAXIMIZE).inv())
            val m = monitor.rcMonitor
            u.SetWindowPos(h, null, m.left, m.top, m.right - m.left, m.bottom - m.top, SEM_ORDEM or WinUser.SWP_FRAMECHANGED)
        } else {
            val (moldura, lugar) = antesDaTelaCheia.remove(w) ?: return
            u.SetWindowLong(h, WinUser.GWL_STYLE, estilo or moldura)
            u.SetWindowPlacement(h, lugar)
            u.SetWindowPos(h, null, 0, 0, 0, 0, WinUser.SWP_NOMOVE or WinUser.SWP_NOSIZE or SEM_ORDEM or WinUser.SWP_FRAMECHANGED)
        }
    }

    /** O Windows guarda a cor como azul-verde-vermelho. */
    internal fun corDoWindows(c: Color) = c.toArgb().let { (it and 0xFF shl 16) or (it and 0xFF00) or (it shr 16 and 0xFF) }

    /** Cantos redondos e vidro (Windows 11). Devolve se o vidro valeu; no Windows 10 o fundo fica quase opaco. */
    fun vidro(w: Window): Boolean = runCatching {
        val h = endereco(w)
        atributo(h, 33, 2) // cantos redondos
        atributo(h, 20, 1) // tema escuro
        val margens = Memory(16).apply { for (i in 0L until 4L) setInt(i * 4, -1) }
        atributo(h, 38, 3) && dwm.DwmExtendFrameIntoClientArea(h, margens) == 0 // vidro (acrílico)
    }.getOrDefault(false)

    // ---------- abrir junto com o Windows ----------

    private const val INICIO = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    private const val NOME = "UFES"
    /** Só o app instalado tem caminho; rodando pelo Gradle não há o que abrir. */
    private val exe: String? get() = System.getProperty("jpackage.app-path")
    val podeIniciarJunto get() = windows && exe != null

    var iniciaJunto: Boolean
        get() = podeIniciarJunto && runCatching { Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, INICIO, NOME) }.getOrDefault(false)
        set(sim) {
            if (!podeIniciarJunto) return
            runCatching {
                if (sim) Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, INICIO, NOME, "\"$exe\" $NA_BANDEJA")
                else if (iniciaJunto) Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, INICIO, NOME)
            }
        }
}

/** Argumento que abre o app só na bandeja, com os widgets, sem a janela. */
const val NA_BANDEJA = "--bandeja"
