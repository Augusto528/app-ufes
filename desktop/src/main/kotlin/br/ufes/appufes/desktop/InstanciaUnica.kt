package br.ufes.appufes.desktop

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock

/**
 * Um app por vez. Ele fica na bandeja (e pode abrir junto com o Windows), então clicar no atalho de novo deve mostrar a janela
 * que já existe, e não abrir outro app com os widgets e a sincronização em dobro.
 */
class InstanciaUnica(private val pasta: File = Dados.pasta) {
    private val pedido get() = File(pasta, "abrir.pedido")
    private var trava: FileLock? = null // o sistema solta a trava quando o app fecha, mesmo que ele trave

    /** Falso se já há um app aberto; aí ele recebe o pedido de mostrar a janela (a não ser que [mostrar] seja falso). */
    fun assumir(mostrar: Boolean): Boolean {
        // Se a pasta não deixar travar, abre assim mesmo: melhor dois apps que nenhum.
        val livre = runCatching {
            trava = RandomAccessFile(File(pasta, "aberto.trava"), "rw").channel.tryLock()
            trava != null
        }.getOrElse { it !is java.nio.channels.OverlappingFileLockException }
        if (livre) pedido.delete() else if (mostrar) runCatching { pedido.writeText("") }
        return livre
    }

    /** Verdadeiro uma vez para cada pedido de outro app para mostrar a janela. */
    fun pediramParaMostrar(): Boolean = pedido.exists() && pedido.delete()

    fun soltar() { runCatching { trava?.channel()?.close() }; trava = null }
}
