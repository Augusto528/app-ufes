package br.ufes.appufes.desktop

import org.json.JSONObject
import java.awt.Desktop
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Login Google do PC: cliente OAuth "App para computador" do projeto do app (o mesmo do celular, então a pasta oculta
 * do Drive é a mesma). Fluxo de loopback com PKCE: abre o navegador e recebe o código em 127.0.0.1.
 * O Google não trata a chave de clientes de computador como segredo: ela vai no instalador (mas fica fora do código).
 */
object Google {
    // Vêm do build (segredos GOOGLE_PC_ID e GOOGLE_PC_CHAVE do repositório), para a chave não ficar no código público.
    private val config = java.util.Properties().apply { Google::class.java.getResourceAsStream("/google.properties")?.use { load(it) } }
    private val CLIENTE: String get() = config.getProperty("id").orEmpty().ifBlank { error("Esta compilação não tem o login Google configurado.") }
    private val CHAVE: String get() = config.getProperty("chave").orEmpty()
    val disponivel get() = config.getProperty("id").orEmpty().isNotBlank()
    private const val ESCOPO = "https://www.googleapis.com/auth/drive.appdata"
    private val prefs = java.util.prefs.Preferences.userRoot().node("br/ufes/appufes/google")

    val conectado get() = prefs.get("refresh", null) != null

    @Volatile private var acesso: Pair<String, Long>? = null

    fun desconectar() { prefs.remove("refresh"); acesso = null }

    private fun b64(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Abre o navegador e espera a pessoa autorizar (até 5 minutos). Bloqueia: chame fora da thread da interface. */
    fun conectar() {
        val verificador = b64(ByteArray(32).also { SecureRandom().nextBytes(it) })
        val desafio = b64(MessageDigest.getInstance("SHA-256").digest(verificador.toByteArray()))
        val estado = b64(ByteArray(16).also { SecureRandom().nextBytes(it) })
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { servidor ->
            servidor.soTimeout = 5 * 60_000
            val retorno = "http://127.0.0.1:${servidor.localPort}"
            val url = "https://accounts.google.com/o/oauth2/v2/auth?client_id=${enc(CLIENTE)}&redirect_uri=${enc(retorno)}&response_type=code" +
                "&scope=${enc(ESCOPO)}&code_challenge=$desafio&code_challenge_method=S256&state=$estado&access_type=offline&prompt=consent"
            Desktop.getDesktop().browse(URI(url))
            val params = servidor.accept().use { s ->
                val linha = s.getInputStream().bufferedReader().readLine() ?: error("O navegador não respondeu.")
                val q = linha.substringAfter("?", "").substringBefore(" ")
                val p = q.split('&').filter { '=' in it }.associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
                val ok = p["code"] != null && p["state"] == estado
                val html = if (ok) "Pronto! Pode fechar esta aba e voltar ao app UFES." else "Não deu certo. Volte ao app UFES e tente de novo."
                val corpo = "<html><meta charset=utf-8><body style='font-family:sans-serif;padding:40px'><h2>$html</h2></body></html>".toByteArray()
                s.getOutputStream().apply {
                    write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${corpo.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    write(corpo); flush()
                }
                p
            }
            require(params["state"] == estado) { "Resposta do login não confere. Tente de novo." }
            val codigo = params["code"] ?: error(if (params["error"] == "access_denied") "Acesso negado no Google." else "O Google não devolveu o código (${params["error"]}).")
            val r = token("code=${enc(codigo)}&redirect_uri=${enc(retorno)}&grant_type=authorization_code&code_verifier=$verificador")
            prefs.put("refresh", r.optString("refresh_token").ifEmpty { error("O Google não mandou a autorização permanente. Tente de novo.") })
            prefs.flush()
            guardar(r)
        }
    }

    /** Token de acesso válido, renovado pelo refresh token quando falta menos de um minuto. */
    fun tokenAcesso(): String {
        acesso?.let { (t, ate) -> if (System.currentTimeMillis() < ate - 60_000) return t }
        val refresh = prefs.get("refresh", null) ?: error("Conecte a conta Google primeiro.")
        val r = runCatching { token("refresh_token=${enc(refresh)}&grant_type=refresh_token") }.getOrElse {
            // Autorização revogada ou expirada: pede o login de novo.
            if ("invalid_grant" in (it.message ?: "")) desconectar()
            throw it
        }
        return guardar(r)
    }

    private fun guardar(r: JSONObject): String {
        val t = r.getString("access_token")
        acesso = t to System.currentTimeMillis() + r.optLong("expires_in", 3600) * 1000
        return t
    }

    private fun token(form: String): JSONObject {
        val c = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        try {
            val corpo = "$form&client_id=${enc(CLIENTE)}&client_secret=${enc(CHAVE)}".toByteArray()
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.outputStream.use { it.write(corpo) }
            val ok = c.responseCode in 200..299
            val texto = (if (ok) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            if (!ok) error("Login Google falhou (${c.responseCode}): ${texto.take(200)}")
            return JSONObject(texto)
        } finally { c.disconnect() }
    }
}
