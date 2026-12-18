package br.ufes.appufes.dominio

/** Só para testes: notas fictícias no formato da planilha "Controle" (aba Cálculo do CRA). Período do curso → semestre: 1º = 2025/1. */
object HistoricoPlanilha {
    data class Registro(val semestre: String, val nome: String, val nota: String)

    val registros = listOf(
        Registro("2025/1", "Cálculo I", "6.2"),
        Registro("2025/1", "Química para Engenharia", "9.1"),
        Registro("2025/1", "Programação I", "7.75"),
        Registro("2025/1", "Introdução à Engenharia Elétrica", "7.4"),
        Registro("2025/1", "Laboratório de Química para Engenharia", "8.35"),
        Registro("2025/1", "Práticas de Laboratório", "8.9"),
        Registro("2025/2", "Cálculo II", "6.8"),
        Registro("2025/2", "Física I", "5.9"),
        Registro("2025/2", "Probabilidade e Estatística", "7.95"),
        Registro("2025/2", "Álgebra Linear", "8.7"),
        Registro("2025/2", "Programação Orientada a Objetos", "7.3"),
        Registro("2025/2", "Fundamentos de Engenharia Ambiental", "8.45"),
        Registro("2025/2", "Desenho Assistido por Computador", "7.05"),
        Registro("2026/1", "Circuitos Elétricos I", "8.59"),
        Registro("2026/1", "Cálculo III", "8.124136996204591"),
        Registro("2026/1", "Cálculo IV", "7.1"),
        Registro("2026/1", "Física II", "6.5625"),
        Registro("2026/1", "Circuitos Lógicos", "7.2375"),
        Registro("2026/1", "Metodologia da Pesquisa Científica", "9.4"),
        Registro("2026/1", "Física Experimental I", "7.8"),
    )
}
