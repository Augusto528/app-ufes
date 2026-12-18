package br.ufes.appufes.dominio

/** Prompt para colar numa IA de chat (fora do app). O app não chama nenhum serviço: você copia, cola e traz a resposta. */
object PromptPlano {
    fun montar(textoDoPdf: String): String = """
Você vai ler o texto de um Plano de Ensino da UFES e responder SOMENTE com um JSON, sem nenhum texto antes ou depois.

Regras:
- Não invente nada. Se o plano não traz uma informação, use null (ou lista vazia).
- "avaliacoes": só as avaliações que compõem a média parcial (MP), na ordem em que aparecem. NÃO inclua a prova final (PF) nem pontos extras.
- "peso": fração da média parcial (ex.: 35% = 0.35). Os pesos devem somar 1. Se a média for aritmética de N avaliações, cada uma tem peso 1/N.
- "tipo": um destes: PROVA, TRABALHO, LISTA, SEMINARIO, PRATICA, OUTRA.
- "assunto": o conteúdo cobrado naquela avaliação, se o plano disser; senão null.
- "mediaAprovacao": a média para passar sem prova final, se o plano disser (ex.: 7 ou 6.7); senão null.
- Números com ponto decimal, não vírgula.

Formato:
{
  "codigo": "ABC12345" ou null,
  "disciplina": "nome" ou null,
  "mediaAprovacao": número ou null,
  "avaliacoes": [{"nome": "P1", "tipo": "PROVA", "peso": 0.35, "assunto": "texto ou null"}],
  "professor": null, "turma": null, "creditos": null, "cargaHoraria": null,
  "horasTeoria": null, "horasExercicio": null, "horasLaboratorio": null,
  "preRequisitos": ["CÓDIGO · NOME"],
  "topicos": [{"titulo": "1. Tópico", "horas": 6}],
  "formulaFinal": "texto da fórmula da média final, ou null",
  "pontosExtras": "regra de pontos extras, ou null",
  "bibliografia": "bibliografia básica, uma referência por linha, ou null"
}

Texto do plano:
<<<
${textoDoPdf.trim()}
>>>
""".trimIndent()
}
