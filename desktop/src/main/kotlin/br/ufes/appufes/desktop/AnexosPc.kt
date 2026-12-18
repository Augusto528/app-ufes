package br.ufes.appufes.desktop

import java.awt.Desktop
import java.awt.FileDialog
import java.io.File
import java.util.UUID

/** Arquivos dos anexos no PC: pasta anexos dentro dos dados do app (%APPDATA%\UFES). Equivalente de ui/Anexos.kt do celular. */
object AnexosPc {
    private val pasta get() = File(Dados.pasta, "anexos").apply { mkdirs() }
    fun arquivo(nome: String) = File(pasta, nome)

    /** Copia o arquivo escolhido para a pasta do app e devolve o nome guardado. */
    fun copiar(origem: File): String {
        val ext = origem.extension.ifBlank { "bin" }
        val nome = "${UUID.randomUUID()}.$ext"
        origem.copyTo(arquivo(nome))
        return nome
    }

    /** Seletor de arquivos do sistema (vários de uma vez). */
    fun escolher(): List<File> {
        val d = FileDialog(null as java.awt.Frame?, "Escolher fotos e arquivos", FileDialog.LOAD).apply { isMultipleMode = true; isVisible = true }
        return d.files.toList()
    }

    fun abrir(nome: String) { runCatching { Desktop.getDesktop().open(arquivo(nome)) } }
    fun ehImagem(nome: String) = nome.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "heic", "gif")
    fun apagar(nome: String) { if (nome.isNotBlank()) arquivo(nome).delete() }
}
