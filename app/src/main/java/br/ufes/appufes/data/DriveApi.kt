package br.ufes.appufes.data

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Chamadas REST mínimas ao Google Drive, só na pasta oculta do app (appDataFolder). */
class DriveApi(private val token: String) {
    /** [modificado]: hora da última gravação no Drive, em ms (0 se não veio). [md5]: do conteúdo, para saber se mudou. */
    data class Arquivo(val id: String, val versao: Long, val modificado: Long = 0, val md5: String? = null)

    class ErroDrive(val codigo: Int, msg: String) : Exception(msg)

    fun buscar(nome: String): Arquivo? = buscarTodos(nome).firstOrNull()

    /** Todas as cópias com esse nome, a mais recente primeiro. */
    fun buscarTodos(nome: String): List<Arquivo> {
        val q = URLEncoder.encode("name = '$nome' and trashed = false", "UTF-8")
        val j = JSONObject(pedir("GET", "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$q&fields=files($CAMPOS)&orderBy=modifiedTime%20desc").decodeToString())
        val a = j.optJSONArray("files") ?: return emptyList()
        return (0 until a.length()).map { ler(a.getJSONObject(it)) }
    }

    /** E-mail da conta Google em uso (para conferir que os dois aparelhos usam a mesma). */
    fun conta(): String? = runCatching {
        JSONObject(pedir("GET", "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)").decodeToString())
            .getJSONObject("user").getString("emailAddress")
    }.getOrNull()

    private fun ler(f: JSONObject) = Arquivo(
        f.getString("id"), f.getString("version").toLong(),
        runCatching { java.time.Instant.parse(f.getString("modifiedTime")).toEpochMilli() }.getOrDefault(0),
        f.optString("md5Checksum").ifEmpty { null },
    )

    /** Arquivos da pasta do app cujo nome começa com [prefixo], mais novos primeiro: (id, nome). */
    // shortcut: uma página só (até [maximo] arquivos); paginar se um dia passar de 1000 anexos.
    fun listar(prefixo: String, maximo: Int = 50): List<Pair<String, String>> {
        val q = URLEncoder.encode("name contains '$prefixo' and trashed = false", "UTF-8")
        val j = JSONObject(pedir("GET", "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$q&fields=files(id,name)&orderBy=name%20desc&pageSize=$maximo").decodeToString())
        val a = j.optJSONArray("files") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.map { it.getString("id") to it.getString("name") }.filter { it.second.startsWith(prefixo) }
    }

    fun apagar(id: String) { pedir("DELETE", "https://www.googleapis.com/drive/v3/files/$id") }

    fun baixar(id: String, destino: File) {
        destino.writeBytes(pedir("GET", "https://www.googleapis.com/drive/v3/files/$id?alt=media"))
    }

    fun criar(nome: String, origem: File): Arquivo {
        val limite = "ufes${System.nanoTime()}"
        val meta = """{"name":"$nome","parents":["appDataFolder"]}"""
        val corpo = ("--$limite\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$limite\r\nContent-Type: application/octet-stream\r\n\r\n").toByteArray() + origem.readBytes() + "\r\n--$limite--\r\n".toByteArray()
        val r = pedir("POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=$CAMPOS", corpo, "multipart/related; boundary=$limite")
        return ler(JSONObject(r.decodeToString()))
    }

    fun atualizar(id: String, origem: File): Arquivo {
        val r = pedir("PATCH", "https://www.googleapis.com/upload/drive/v3/files/$id?uploadType=media&fields=$CAMPOS", origem.readBytes(), "application/octet-stream")
        return ler(JSONObject(r.decodeToString()))
    }

    private companion object { const val CAMPOS = "id,version,modifiedTime,md5Checksum" }

    private fun pedir(metodo: String, url: String, corpo: ByteArray? = null, tipo: String? = null): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection não aceita PATCH: o Drive aceita o método pelo cabeçalho.
            if (metodo == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = metodo
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (corpo != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", tipo)
                c.setFixedLengthStreamingMode(corpo.size)
                c.outputStream.use { it.write(corpo) }
            }
            val codigo = c.responseCode
            if (codigo !in 200..299) throw ErroDrive(codigo, "Drive respondeu $codigo: " + (c.errorStream?.readBytes()?.decodeToString()?.take(300) ?: ""))
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }
}
