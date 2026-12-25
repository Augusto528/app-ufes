package br.ufes.appufes.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import br.ufes.appufes.dominio.ProcuraVersao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ao abrir o app, e pelo botão dos Ajustes, procura versão nova nas releases públicas de augusto528.github.io
 * (o código fica privado; só os APKs são copiados para lá, ver scripts/espelhar-apk.sh).
 * Baixa o APK e abre o instalador do Android, que sempre pede um toque em "Instalar".
 */
object Atualizacao {
    private const val API = "https://api.github.com/repos/augusto528/augusto528.github.io/releases/latest"

    private class Nova(val versao: String, val url: String, val notas: String)

    /** Versão nova à espera da resposta da pessoa: enquanto não é nula, o [Dialogo] aparece. */
    private var nova by mutableStateOf<Nova?>(null)

    /** Procura agora; se houver versão nova, abre o [Dialogo]. */
    suspend fun procurar(ctx: Context): ProcuraVersao {
        // APK de teste (debug) não se atualiza sozinho.
        if (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) return ProcuraVersao.VERSAO_DE_TESTE
        val local = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: return ProcuraVersao.FALHOU
        val achada = withContext(Dispatchers.IO) { runCatching { buscar() } }.getOrElse { return ProcuraVersao.FALHOU }
        return ProcuraVersao.comparar(achada?.versao, local).also { if (it == ProcuraVersao.DISPONIVEL) nova = achada }
    }

    /** Nulo enquanto a release não tem o APK. */
    private fun buscar(): Nova? {
        val c = URL(API).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val assets = j.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        return Nova(j.getString("tag_name"), apk.getString("browser_download_url"), j.optString("body"))
    }

    private fun baixar(url: String, destino: File, progresso: (Float) -> Unit) {
        destino.parentFile!!.mkdirs()
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        val total = c.contentLengthLong.takeIf { it > 0 }
        c.inputStream.use { ent ->
            destino.outputStream().use { sai ->
                val buf = ByteArray(64 * 1024)
                var lido = 0L
                while (true) {
                    val n = ent.read(buf)
                    if (n < 0) break
                    sai.write(buf, 0, n)
                    lido += n
                    if (total != null) progresso(lido.toFloat() / total)
                }
            }
        }
    }

    @Composable
    fun Dialogo(ctx: Context) {
        var progresso by remember { mutableStateOf<Float?>(null) } // não nulo = baixando
        var aviso by remember { mutableStateOf<String?>(null) }
        val escopo = rememberCoroutineScope()
        LaunchedEffect(Unit) {
            // Versão da Play Store: quem atualiza é a loja.
            if (!br.ufes.appufes.BuildConfig.LOJA) procurar(ctx)
        }
        val n = nova ?: return
        val baixando = progresso != null
        AlertDialog(
            onDismissRequest = { if (!baixando) nova = null },
            title = { Text("Nova versão ${n.versao.removePrefix("v")}") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    progresso?.let { p -> LinearProgressIndicator(progress = { p }) }
                    aviso?.let { Text(it) }
                    if (!baixando && aviso == null) Text(n.notas.ifBlank { "Toque em Atualizar para baixar e instalar." })
                }
            },
            confirmButton = {
                TextButton(enabled = !baixando, onClick = {
                    // Na primeira vez o Android pede para permitir instalar apps a partir do UFES.
                    if (!ctx.packageManager.canRequestPackageInstalls()) {
                        aviso = "Permita \"Instalar apps desconhecidos\" para o UFES, volte e toque em Atualizar de novo."
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        return@TextButton
                    }
                    aviso = null
                    progresso = 0f
                    escopo.launch {
                        val apk = File(ctx.cacheDir, "atualizacao/ufes.apk")
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { baixar(n.url, apk) { p -> progresso = p } }.isSuccess
                        }
                        progresso = null
                        if (!ok) {
                            aviso = "Não deu para baixar. Confira a internet e tente de novo."
                            return@launch
                        }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", apk)
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        nova = null
                    }
                }) { Text("Atualizar") }
            },
            dismissButton = { TextButton(enabled = !baixando, onClick = { nova = null }) { Text("Agora não") } },
        )
    }
}
