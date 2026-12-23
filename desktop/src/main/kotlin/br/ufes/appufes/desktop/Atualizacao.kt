package br.ufes.appufes.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import br.ufes.appufes.dominio.Versao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/**
 * Atualização do PC, como no celular: procura versão nova, baixa o instalador e reabre o app já atualizado.
 * O .msi fica na release do próprio app-ufes (windows.yml); o celular olha o repositório do site.
 */
object Atualizacao {
    private const val API = "https://api.github.com/repos/Augusto528/app-ufes/releases/latest"
    private const val INTERVALO = 6 * 60 * 60 * 1000L // o app passa dias na bandeja sem ser reaberto
    private val pasta get() = File(System.getProperty("java.io.tmpdir"), "ufes-atualizacao")

    class Nova(val versao: String, val url: String, val notas: String, val sha256: String?)

    /** Nulo enquanto a release não tem o .msi: ele entra alguns minutos depois do APK. */
    fun ler(json: String): Nova? {
        val j = JSONObject(json)
        val arquivos = j.getJSONArray("assets")
        val msi = (0 until arquivos.length()).map { arquivos.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".msi") } ?: return null
        val sha = msi.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
        return Nova(j.getString("tag_name"), msi.getString("browser_download_url"), j.optString("body"), sha)
    }

    private fun buscar(): Nova? = runCatching {
        val c = URI(API).toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        ler(c.inputStream.use { it.readBytes().decodeToString() })
    }.getOrNull()

    /** Baixa e confere o SHA-256 informado pelo GitHub; arquivo cortado ou trocado não chega ao instalador. */
    fun baixar(url: String, sha256: String?, destino: File, progresso: (Float) -> Unit) {
        destino.parentFile.mkdirs()
        val c = URI(url).toURL().openConnection()
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        val total = c.contentLengthLong.takeIf { it > 0 }
        val soma = MessageDigest.getInstance("SHA-256")
        c.getInputStream().use { ent ->
            destino.outputStream().use { sai ->
                val buf = ByteArray(64 * 1024)
                var lido = 0L
                while (true) {
                    val n = ent.read(buf)
                    if (n < 0) break
                    sai.write(buf, 0, n)
                    soma.update(buf, 0, n)
                    lido += n
                    progresso(if (total != null) lido.toFloat() / total else 0f)
                }
            }
        }
        val obtido = soma.digest().joinToString("") { "%02x".format(it) }
        if (sha256 != null && !obtido.equals(sha256, ignoreCase = true)) {
            destino.delete()
            error("O instalador baixado não confere.")
        }
    }

    // O Windows não troca arquivos em uso: um PowerShell à parte espera o app fechar, instala e abre de novo.
    // Os caminhos vão por variáveis de ambiente (nome de usuário com espaço ou acento) e o texto não usa aspas duplas.
    private val ROTEIRO = listOf(
        "\$ErrorActionPreference = 'SilentlyContinue'",
        "Get-Process | Where-Object { \$_.Path -eq \$env:UFES_EXE } | Wait-Process -Timeout 60",
        "\$aspas = [string][char]34",
        "Start-Process -FilePath \$env:UFES_INSTALADOR -ArgumentList ('/i ' + \$aspas + \$env:UFES_MSI + \$aspas + ' /passive /norestart') -Wait",
        "Remove-Item -LiteralPath \$env:UFES_MSI",
        "Start-Process -FilePath \$env:UFES_EXE", // também se a instalação falhar: volta a versão que estava
    ).joinToString("; ")

    /** Deixa a instalação agendada para quando o app fechar; quem chama fecha o app em seguida. */
    fun instalarAoFechar(msi: File, exe: String, instalador: String = "msiexec.exe", powershell: String = "powershell.exe"): Process =
        ProcessBuilder(powershell, "-NoProfile", "-NonInteractive", "-Command", ROTEIRO).apply {
            environment()["UFES_EXE"] = exe
            environment()["UFES_MSI"] = msi.absolutePath
            environment()["UFES_INSTALADOR"] = instalador
            directory(File(System.getProperty("java.io.tmpdir"))) // não segura a pasta do app
            redirectErrorStream(true)
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
        }.start()

    @Composable
    fun Dialogo(fecharApp: () -> Unit) {
        // Só o app instalado tem versão e caminho; rodando pelo Gradle não há o que atualizar.
        val local = System.getProperty("jpackage.app-version") ?: return
        val exe = System.getProperty("jpackage.app-path") ?: return
        var nova by remember { mutableStateOf<Nova?>(null) }
        var recusada by remember { mutableStateOf<String?>(null) } // "Agora não" vale até reabrir o app
        var progresso by remember { mutableStateOf<Float?>(null) } // não nulo = baixando
        var aviso by remember { mutableStateOf<String?>(null) }
        var baixa by remember { mutableStateOf<Job?>(null) }
        val escopo = rememberCoroutineScope()
        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) { pasta.deleteRecursively() } // sobra de um download interrompido
            while (true) {
                if (nova == null) nova = withContext(Dispatchers.IO) { buscar() }?.takeIf { Versao.maisNova(it.versao, local) && it.versao != recusada }
                delay(INTERVALO)
            }
        }
        val n = nova ?: return
        val baixando = progresso != null
        fun agoraNao() { recusada = n.versao; nova = null; aviso = null }
        AlertDialog(
            onDismissRequest = { if (!baixando) agoraNao() },
            title = { Text("Nova versão ${n.versao.removePrefix("v")}") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    progresso?.let { p ->
                        Text("Baixando… ${(p * 100).toInt()}%. O app fecha para instalar e abre de novo sozinho.")
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    }
                    aviso?.let { Text(it) }
                    if (!baixando && aviso == null) Text(n.notas.ifBlank { "Clique em Atualizar para baixar e instalar." })
                }
            },
            confirmButton = {
                TextButton(enabled = !baixando, onClick = {
                    aviso = null
                    progresso = 0f
                    baixa = escopo.launch {
                        try {
                            val msi = File(pasta, "ufes-${n.versao}.msi")
                            withContext(Dispatchers.IO) {
                                baixar(n.url, n.sha256, msi) { p -> ensureActive(); progresso = p }
                                instalarAoFechar(msi, exe)
                            }
                            fecharApp()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            aviso = "Não deu para atualizar. Confira a internet e tente de novo."
                        } finally {
                            progresso = null
                        }
                    }
                }) { Text("Atualizar") }
            },
            dismissButton = { TextButton(onClick = { if (baixando) baixa?.cancel() else agoraNao() }) { Text(if (baixando) "Cancelar" else "Agora não") } },
        )
    }
}
