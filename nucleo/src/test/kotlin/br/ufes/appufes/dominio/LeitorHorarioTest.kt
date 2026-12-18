package br.ufes.appufes.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalTime

/** Palavras e posições do Horário Individual 2026/2 do Augusto (pdftotext -bbox), sem a linha com nome e matrícula. */
class LeitorHorarioTest {
    private val palavras = javaClass.getResource("/horario-individual-2026-2.tsv")!!.readText().lines().filter { it.isNotBlank() }.map {
        val c = it.split("\t")
        LeitorHorario.Palavra(c[0], c[1].toDouble(), c[2].toDouble(), c[3].toDouble(), c[4].toDouble())
    }
    private val r = LeitorHorario.ler(palavras)
    private fun m(nome: String) = r.materias.single { it.nome == nome }
    private fun h(x: Int) = LocalTime.of(x, 0)

    @Test fun semestreEMateriasDoPdf() {
        assertEquals("2026/2", r.semestre)
        assertEquals(
            listOf("Algoritmos Numéricos", "Circuitos Elétricos II", "Eletromagnetismo I", "Física IV", "Introdução às Variáveis Complexas", "Sistemas Embarcados I", "Visão Computacional"),
            r.materias.map { it.nome },
        )
        r.materias.forEach { assertNotNull("${it.textoPdf} fora da matriz", it.catalogo) }
    }

    @Test fun blocosJuntamHorasSeguidas() {
        assertEquals(
            listOf(LeitorHorario.Bloco(MONDAY, h(7), h(9)), LeitorHorario.Bloco(WEDNESDAY, h(7), h(9)), LeitorHorario.Bloco(FRIDAY, h(7), h(9))),
            m("Sistemas Embarcados I").blocos,
        )
        assertEquals(
            listOf(LeitorHorario.Bloco(TUESDAY, h(7), h(9)), LeitorHorario.Bloco(TUESDAY, h(11), h(12)), LeitorHorario.Bloco(THURSDAY, h(7), h(9))),
            m("Circuitos Elétricos II").blocos,
        )
        assertEquals(listOf(LeitorHorario.Bloco(FRIDAY, h(9), h(11))), m("Introdução às Variáveis Complexas").blocos)
    }

    @Test fun cargaHorariaDeduzidaBateComAMatriz() {
        val esperado = mapOf(
            "Sistemas Embarcados I" to 90, "Circuitos Elétricos II" to 75, "Eletromagnetismo I" to 60, "Física IV" to 60,
            "Algoritmos Numéricos" to 60, "Introdução às Variáveis Complexas" to 30, "Visão Computacional" to 60,
        )
        r.materias.forEach {
            assertEquals(it.nome, esperado[it.nome], it.cargaHoraria)
            assertEquals(it.nome, it.catalogo!!.cargaHoraria, it.cargaHoraria)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun pdfQueNaoEhHorarioDaErroClaro() {
        LeitorHorario.ler(listOf(LeitorHorario.Palavra("Boleto", 0.0, 0.0, 10.0, 10.0)))
    }
}
