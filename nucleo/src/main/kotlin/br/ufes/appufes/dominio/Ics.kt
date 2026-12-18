package br.ufes.appufes.dominio

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Arquivo .ics (RFC 5545) com as avaliações como eventos de dia inteiro, para importar em qualquer agenda. */
object Ics {
    private val DIA = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

    private fun esc(t: String) = t.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    fun gerar(provas: List<EventosAgenda.Prova>, agora: Instant = Instant.now()): String = buildString {
        fun linha(s: String) = append(s).append("\r\n")
        linha("BEGIN:VCALENDAR"); linha("VERSION:2.0"); linha("PRODID:-//app-ufes//avaliacoes//PT"); linha("CALSCALE:GREGORIAN")
        provas.sortedBy { it.data }.forEach { p ->
            linha("BEGIN:VEVENT")
            linha("UID:" + "${p.materia}|${p.nome}|${p.data}".hashCode().toUInt().toString(16) + "@app-ufes")
            linha("DTSTAMP:" + STAMP.format(agora))
            linha("DTSTART;VALUE=DATE:" + p.data.format(DIA))
            linha("DTEND;VALUE=DATE:" + p.data.plusDays(1).format(DIA))
            linha("SUMMARY:" + esc("${p.nome} · ${p.materia}"))
            val desc = listOf(p.tipo, p.assunto).filter { it.isNotBlank() }.joinToString("\n")
            if (desc.isNotBlank()) linha("DESCRIPTION:" + esc(desc))
            linha("END:VEVENT")
        }
        linha("END:VCALENDAR")
    }
}
