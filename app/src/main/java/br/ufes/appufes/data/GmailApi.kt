package br.ufes.appufes.data

import android.util.Base64
import br.ufes.appufes.dominio.LeitorEmailNotas
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Leitura do Gmail (escopo gmail.readonly): só lista e lê mensagens; nada é alterado na caixa. */
class GmailApi(private val token: String) {
    class ErroGmail(val codigo: Int, msg: String) : Exception(msg)

    /** E-mails recentes que falam em nota; o texto fica só no aparelho. */
    fun buscar(dias: Int = 120, maximo: Int = 40): List<LeitorEmailNotas.Email> {
        val q = URLEncoder.encode("newer_than:${dias}d -in:sent -in:chats (nota OR notas OR resultado OR resultados OR conceito)", "UTF-8")
        val lista = JSONObject(get("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=$maximo&q=$q"))
        val ids = lista.optJSONArray("messages") ?: return emptyList()
        return (0 until ids.length()).map { i ->
            val m = JSONObject(get("https://gmail.googleapis.com/gmail/v1/users/me/messages/${ids.getJSONObject(i).getString("id")}?format=full"))
            val payload = m.getJSONObject("payload")
            val cab = payload.optJSONArray("headers")
            fun cabecalho(nome: String) = (0 until (cab?.length() ?: 0)).map { cab!!.getJSONObject(it) }
                .firstOrNull { it.optString("name").equals(nome, true) }?.optString("value").orEmpty()
            LeitorEmailNotas.Email(m.getString("id"), cabecalho("From"), cabecalho("Subject"), texto(payload) ?: m.optString("snippet"))
        }
    }

    /** Prefere a parte text/plain; senão tira as tags do text/html. */
    private fun texto(parte: JSONObject): String? {
        val tipo = parte.optString("mimeType")
        val dados = parte.optJSONObject("body")?.optString("data").orEmpty()
        if (dados.isNotEmpty() && tipo == "text/plain") return decodificar(dados)
        val filhas = parte.optJSONArray("parts")
        if (filhas != null) {
            val todas = (0 until filhas.length()).map { filhas.getJSONObject(it) }
            todas.firstOrNull { it.optString("mimeType") == "text/plain" }?.let { texto(it) }?.let { return it }
            todas.firstNotNullOfOrNull { texto(it) }?.let { return it }
        }
        if (dados.isNotEmpty() && tipo == "text/html") {
            return decodificar(dados).replace(Regex("(?i)<br\\s*/?>|</p>|</tr>|</div>"), "\n").replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ").replace("&amp;", "&")
        }
        return null
    }

    private fun decodificar(d: String) = Base64.decode(d, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING).decodeToString()

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.setRequestProperty("Authorization", "Bearer $token")
            val codigo = c.responseCode
            if (codigo !in 200..299) {
                val erro = c.errorStream?.readBytes()?.decodeToString().orEmpty()
                throw ErroGmail(codigo, when {
                    "accessNotConfigured" in erro || "SERVICE_DISABLED" in erro -> "A Gmail API não está ativada no projeto do Google Cloud."
                    codigo == 403 -> "O Google recusou o acesso ao e-mail (a UFES pode bloquear apps externos)."
                    codigo == 401 -> "O acesso expirou. Conecte o e-mail de novo."
                    else -> "Gmail respondeu $codigo."
                })
            }
            return c.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            c.disconnect()
        }
    }
}
