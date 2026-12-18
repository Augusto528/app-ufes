package br.ufes.appufes.dominio

import java.time.DayOfWeek
import java.time.LocalTime

/** Planejador de matrícula: horários digitados por você e conflitos entre as matérias escolhidas. */
object Planejador {
    data class Bloco(val dia: DayOfWeek, val inicio: LocalTime, val fim: LocalTime)

    private val DIAS = listOf("SEG", "TER", "QUA", "QUI", "SEX", "SAB", "DOM")

    /** "SEG 08:00-10:00; QUA 8-10" -> blocos. Devolve nulo se algum pedaço não for entendido. */
    fun ler(texto: String): List<Bloco>? = texto.split(';', ',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.map { parte ->
        val m = Regex("""^([A-Za-zÁÉáé]{3})\w*\s+(\d{1,2})(?::(\d{2}))?\s*[-–às ]+\s*(\d{1,2})(?::(\d{2}))?$""").find(parte) ?: return null
        val dia = DIAS.indexOf(m.groupValues[1].uppercase().replace('Á', 'A')).takeIf { it >= 0 } ?: return null
        val ini = runCatching { LocalTime.of(m.groupValues[2].toInt(), m.groupValues[3].ifEmpty { "0" }.toInt()) }.getOrNull() ?: return null
        val fim = runCatching { LocalTime.of(m.groupValues[4].toInt(), m.groupValues[5].ifEmpty { "0" }.toInt()) }.getOrNull() ?: return null
        if (fim <= ini) return null
        Bloco(DayOfWeek.of(dia + 1), ini, fim)
    }

    fun escrever(blocos: List<Bloco>): String = blocos.joinToString("; ") { "${DIAS[it.dia.value - 1]} ${it.inicio}-${it.fim}" }

    /** Pares de matérias que se sobrepõem em algum horário (encostar não conta). */
    fun conflitos(materias: Map<String, List<Bloco>>): List<Pair<String, String>> {
        val nomes = materias.keys.toList()
        return nomes.flatMapIndexed { i, a ->
            nomes.drop(i + 1).filter { b ->
                materias.getValue(a).any { x -> materias.getValue(b).any { y -> x.dia == y.dia && x.inicio < y.fim && y.inicio < x.fim } }
            }.map { a to it }
        }
    }
}
