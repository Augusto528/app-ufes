package br.ufes.appufes.data

import br.ufes.appufes.dominio.LeitorPlano
import br.ufes.appufes.dominio.TipoAvaliacao
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** Lê o JSON que a IA devolveu (ver PromptPlano) e valida. Erro = IllegalArgumentException com a explicação. */
object RespostaIa {
    fun ler(resposta: String): LeitorPlano.Resultado {
        val bruto = resposta.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val ini = bruto.indexOf('{')
        val fim = bruto.lastIndexOf('}')
        require(ini >= 0 && fim > ini) { "A resposta não tem um JSON. Cole a resposta inteira da IA." }
        val j = runCatching { JSONObject(bruto.substring(ini, fim + 1)) }.getOrElse { throw IllegalArgumentException("O JSON da resposta está quebrado. Peça para a IA responder de novo só com o JSON.") }

        val avs = (j.optJSONArray("avaliacoes") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { i ->
                val a = arr.getJSONObject(i)
                val nome = a.texto("nome") ?: throw IllegalArgumentException("Avaliação ${i + 1} sem nome.")
                val peso = a.decimal("peso")?.takeIf { it.signum() > 0 } ?: throw IllegalArgumentException("Avaliação $nome sem peso válido.")
                val tipo = a.texto("tipo")?.let { t -> TipoAvaliacao.entries.firstOrNull { it.name == t.uppercase() } } ?: LeitorPlano.tipoDe(nome)
                Triple(LeitorPlano.AvaliacaoLida(nome, peso, tipo), nome, a.texto("assunto"))
            }
        }
        require(avs.map { it.second.uppercase() }.toSet().size == avs.size) { "A resposta repete o nome de uma avaliação." }
        val soma = avs.fold(BigDecimal.ZERO) { s, a -> s + a.first.peso }
        // Pesos que não somam 1 ainda funcionam (a média divide pela soma), mas costuma ser erro de leitura: avisa.
        val origem = if (avs.isNotEmpty() && (soma - BigDecimal.ONE).abs() > BigDecimal("0.01")) "resposta da IA, pesos somam ${soma.stripTrailingZeros().toPlainString()} (confira)" else "resposta da IA (confira)"

        val dist = listOf("horasTeoria", "horasExercicio", "horasLaboratorio").map { j.inteiro(it) }
        val extras = LeitorPlano.Extras(
            professor = j.texto("professor"),
            turma = j.texto("turma"),
            creditos = j.inteiro("creditos"),
            cargaHoraria = j.inteiro("cargaHoraria"),
            distribuicao = if (dist.all { it != null }) Triple(dist[0]!!, dist[1]!!, dist[2]!!) else null,
            preRequisitos = j.optJSONArray("preRequisitos")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).trim().ifBlank { null } } }.orEmpty(),
            topicos = j.optJSONArray("topicos")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { t -> t.texto("titulo")?.let { it to t.inteiro("horas") } } }
            }.orEmpty(),
            formulaFinal = j.texto("formulaFinal"),
            pontosExtras = j.texto("pontosExtras"),
            assuntos = avs.mapNotNull { (_, n, s) -> s?.let { n to it } }.toMap(),
            bibliografia = j.texto("bibliografia"),
        )
        return LeitorPlano.Resultado(
            codigo = j.texto("codigo"),
            disciplina = j.texto("disciplina"),
            avaliacoes = avs.map { it.first },
            mediaAprovacao = j.decimal("mediaAprovacao")?.takeIf { it.signum() > 0 && it <= BigDecimal.TEN },
            origem = origem,
            trecho = "",
            extras = extras,
        )
    }

    private fun JSONObject.texto(k: String): String? =
        if (isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun JSONObject.decimal(k: String): BigDecimal? = texto(k)?.replace(',', '.')?.toBigDecimalOrNull()

    private fun JSONObject.inteiro(k: String): Int? = decimal(k)?.toInt()
}
