package br.ufes.appufes.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/** Fotos e PDFs anexados (anexos e certificados), guardados na pasta do app. A sincronização leva os arquivos pelo Drive (Sincronizador). */
object Anexos {
    private fun pasta(ctx: Context) = File(ctx.filesDir, "anexos").apply { mkdirs() }

    fun arquivo(ctx: Context, nome: String) = File(pasta(ctx), nome)

    /** Copia o arquivo escolhido para o app e devolve o nome guardado. */
    fun copiar(ctx: Context, origem: Uri): String {
        val tipo = ctx.contentResolver.getType(origem)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(tipo) ?: "bin"
        val nome = "${UUID.randomUUID()}.$ext"
        ctx.contentResolver.openInputStream(origem)!!.use { e -> arquivo(ctx, nome).outputStream().use { e.copyTo(it) } }
        return nome
    }

    /** Arquivo novo para a câmera gravar a foto; devolve o nome e a Uri para o TakePicture. */
    fun novaFoto(ctx: Context): Pair<String, Uri> {
        val nome = "${UUID.randomUUID()}.jpg"
        return nome to uri(ctx, nome)
    }

    fun uri(ctx: Context, nome: String): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", arquivo(ctx, nome))

    fun abrir(ctx: Context, nome: String) {
        val ext = nome.substringAfterLast('.', "")
        val tipo = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri(ctx, nome), tipo)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(Intent.createChooser(i, "Abrir com").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Nome do arquivo como aparece no aparelho de origem, sem a extensão (para o rótulo). */
    fun nomeOriginal(ctx: Context, origem: Uri): String = runCatching {
        ctx.contentResolver.query(origem, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.').orEmpty()

    fun ehImagem(nome: String) = nome.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "heic", "gif")

    fun apagar(ctx: Context, nome: String) { if (nome.isNotBlank()) arquivo(ctx, nome).delete() }
}
