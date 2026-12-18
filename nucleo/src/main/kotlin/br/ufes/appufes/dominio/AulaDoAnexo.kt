package br.ufes.appufes.dominio

import java.time.LocalDate

object AulaDoAnexo {
    /** Aula sugerida ao criar um anexo: a de hoje, se houver; senão a última que já passou (anotações passadas a limpo depois). */
    fun sugerida(hoje: LocalDate, datasDeAula: Collection<LocalDate>): LocalDate? =
        datasDeAula.filter { it <= hoje }.maxOrNull()

    /** Aulas que aparecem para escolher: as [n] mais recentes até hoje, mais a já escolhida. */
    fun opcoes(hoje: LocalDate, datasDeAula: Collection<LocalDate>, escolhida: LocalDate?, n: Int = 8): List<LocalDate> =
        (datasDeAula.filter { it <= hoje }.distinct().sortedDescending().take(n) + listOfNotNull(escolhida)).distinct().sortedDescending()
}
