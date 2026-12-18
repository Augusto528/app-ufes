package br.ufes.appufes.dominio

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/** Monta os eventos que o app grava na agenda. Puro, para testar sem Android. */
object EventosAgenda {
    const val MARCA = "#app-ufes"

    data class Prova(val materia: String, val nome: String, val tipo: String, val data: LocalDate, val assunto: String)
    data class Aula(val materia: String, val dia: DayOfWeek, val inicio: LocalTime, val fim: LocalTime, val sala: String, val de: LocalDate, val ate: LocalDate)

    data class Evento(
        val titulo: String,
        val descricao: String,
        val local: String,
        val inicioMs: Long,
        /** Fim (eventos únicos). */
        val fimMs: Long? = null,
        /** Duração RFC 5545 (eventos que repetem). */
        val duracao: String? = null,
        val diaInteiro: Boolean = false,
        val fuso: String,
        val regra: String? = null,
        val excecoes: String? = null,
        /** Minutos antes do início para avisar. */
        val avisos: List<Long> = emptyList(),
    )

    private val UTC_RFC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    /** Prova = evento de dia inteiro, com aviso 3 dias e 1 dia antes, às 9h. */
    fun prova(p: Prova, zona: ZoneId): Evento {
        val inicio = p.data.atStartOfDay(ZoneOffset.UTC).toInstant()
        val avisos = listOf(3L, 1L).map { dias -> Duration.between(p.data.minusDays(dias).atTime(9, 0).atZone(zona).toInstant(), inicio).toMinutes() }
        return Evento(
            titulo = "${p.nome} · ${p.materia}",
            descricao = listOf(p.tipo, p.assunto).filter { it.isNotBlank() }.joinToString("\n") + "\n$MARCA",
            local = "",
            inicioMs = inicio.toEpochMilli(),
            fimMs = inicio.plus(Duration.ofDays(1)).toEpochMilli(),
            diaInteiro = true,
            fuso = "UTC",
            avisos = avisos,
        )
    }

    /** Data do calendário acadêmico = evento de dia inteiro (pode durar vários dias), sem aviso. */
    fun academico(e: CalendarioUfes.Evento): Evento {
        val inicio = e.inicio.atStartOfDay(ZoneOffset.UTC).toInstant()
        return Evento(
            titulo = e.nome, descricao = "${e.fonte}\n$MARCA", local = "", inicioMs = inicio.toEpochMilli(),
            fimMs = e.fim.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), diaInteiro = true, fuso = "UTC",
        )
    }

    /** Horário da grade = evento semanal até o fim da vigência, sem os dias de feriado. Nulo se não cai nenhum dia. */
    fun aula(a: Aula, feriados: List<Pair<LocalDate, LocalDate>>, zona: ZoneId): Evento? {
        val primeiro = a.de.with(TemporalAdjusters.nextOrSame(a.dia))
        if (primeiro > a.ate) return null
        val fora = generateSequence(primeiro) { it.plusWeeks(1) }.takeWhile { it <= a.ate }
            .filter { d -> feriados.any { (i, f) -> d in i..f } }
            .map { a.inicio.atDate(it).atZone(zona).withZoneSameInstant(ZoneOffset.UTC).format(UTC_RFC) }.toList()
        return Evento(
            titulo = a.materia,
            descricao = MARCA,
            local = a.sala,
            inicioMs = primeiro.atTime(a.inicio).atZone(zona).toInstant().toEpochMilli(),
            duracao = "P${Duration.between(a.inicio, a.fim).seconds}S",
            fuso = zona.id,
            regra = "FREQ=WEEKLY;UNTIL=" + a.ate.atTime(23, 59, 59).atZone(zona).withZoneSameInstant(ZoneOffset.UTC).format(UTC_RFC),
            excecoes = fora.joinToString(",").ifEmpty { null },
        )
    }
}
