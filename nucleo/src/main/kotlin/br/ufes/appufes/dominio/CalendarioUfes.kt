package br.ufes.appufes.dominio

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Calendário acadêmico da graduação presencial da UFES (campus de Goiabeiras/Vitória), copiado dos documentos oficiais:
 * - 2026: Res. CEPE 139/2025, alterada pela Res. 144/2026 e pela Decisão Ad Referendum CEPE 10/2026 (término 2026/2 em 16/12, provas finais 17 a 21/12).
 * - 2027: anexo da Res. CEPE 173/2026 (prograd.ufes.br/calendario).
 * A UFES pode alterar datas; confira em prograd.ufes.br/calendario quando houver mudança.
 */
object CalendarioUfes {
    enum class Tipo { SEMESTRE, PRAZO, PROVAS, FERIADO, RECESSO }

    data class Evento(val inicio: LocalDate, val fim: LocalDate, val nome: String, val tipo: Tipo, val fonte: String)

    private const val R26 = "Res. CEPE 139/2025 e Decisão Ad Referendum CEPE 10/2026"
    private const val R27 = "Res. CEPE 173/2026"

    private fun d(dia: Int, mes: Int, ano: Int) = LocalDate.of(ano, mes, dia)
    private fun e(i: LocalDate, f: LocalDate, nome: String, tipo: Tipo, fonte: String) = Evento(i, f, nome, tipo, fonte)
    private fun e(i: LocalDate, nome: String, tipo: Tipo, fonte: String) = Evento(i, i, nome, tipo, fonte)

    private val semestresEmbutidos = mapOf(
        "2026/1" to (d(16, 3, 2026) to d(18, 7, 2026)),
        "2026/2" to (d(10, 8, 2026) to d(16, 12, 2026)),
        "2027/1" to (d(8, 3, 2027) to d(13, 7, 2027)),
        "2027/2" to (d(9, 8, 2027) to d(14, 12, 2027)),
    )

    private val embutidos: List<Evento> = listOf(
        // 2026/2 (final)
        e(d(16, 12, 2026), "Último dia letivo de 2026/2", Tipo.SEMESTRE, R26),
        e(d(17, 12, 2026), d(21, 12, 2026), "Provas finais de 2026/2", Tipo.PROVAS, R26),
        e(d(14, 12, 2026), d(21, 12, 2026), "Acompanhar notas e pedir retificação (2026/2)", Tipo.PRAZO, R26),
        e(d(22, 12, 2026), d(31, 12, 2026), "Recesso acadêmico", Tipo.RECESSO, R26),
        e(d(25, 12, 2026), "Natal", Tipo.FERIADO, R26),
        // 2027/1
        e(d(1, 1, 2027), "Confraternização Universal", Tipo.FERIADO, R27),
        e(d(8, 2, 2027), d(9, 2, 2027), "Carnaval", Tipo.FERIADO, R27),
        e(d(10, 2, 2027), "Quarta-feira de Cinzas", Tipo.FERIADO, R27),
        e(d(22, 2, 2027), d(26, 2, 2027), "Solicitação de matrícula em disciplinas (Portal do Aluno) 2027/1", Tipo.PRAZO, R27),
        e(d(5, 3, 2027), "Resultado provisório da matrícula 2027/1", Tipo.PRAZO, R27),
        e(d(8, 3, 2027), "Início do semestre 2027/1", Tipo.SEMESTRE, R27),
        e(d(8, 3, 2027), d(11, 3, 2027), "Cancelamento de disciplina (Portal do Aluno) 2027/1", Tipo.PRAZO, R27),
        e(d(8, 3, 2027), d(25, 3, 2027), "Trancamento de curso (Portal do Aluno) 2027/1", Tipo.PRAZO, R27),
        e(d(25, 3, 2027), d(29, 3, 2027), "Ajuste de matrícula (Portal do Aluno) 2027/1", Tipo.PRAZO, R27),
        e(d(26, 3, 2027), "Sexta-feira Santa", Tipo.FERIADO, R27),
        e(d(27, 3, 2027), "Recesso", Tipo.RECESSO, R27),
        e(d(5, 4, 2027), "Nossa Senhora da Penha", Tipo.FERIADO, R27),
        e(d(5, 4, 2027), d(9, 4, 2027), "Pedido do art. 17 (Res. 58/2008) 2027/1", Tipo.PRAZO, R27),
        e(d(21, 4, 2027), "Tiradentes", Tipo.FERIADO, R27),
        e(d(1, 5, 2027), "Dia do Trabalho", Tipo.FERIADO, R27),
        e(d(27, 5, 2027), "Corpus Christi", Tipo.FERIADO, R27),
        e(d(28, 5, 2027), d(29, 5, 2027), "Recesso", Tipo.RECESSO, R27),
        e(d(6, 7, 2027), d(13, 7, 2027), "Avaliação docente 2027/1", Tipo.PRAZO, R27),
        e(d(13, 7, 2027), "Último dia letivo de 2027/1", Tipo.SEMESTRE, R27),
        e(d(14, 7, 2027), d(20, 7, 2027), "Provas finais de 2027/1", Tipo.PROVAS, R27),
        e(d(13, 7, 2027), d(21, 7, 2027), "Acompanhar notas e pedir retificação (2027/1)", Tipo.PRAZO, R27),
        e(d(21, 7, 2027), d(31, 7, 2027), "Recesso acadêmico", Tipo.RECESSO, R27),
        // 2027/2
        e(d(26, 7, 2027), d(30, 7, 2027), "Solicitação de matrícula em disciplinas (Portal do Aluno) 2027/2", Tipo.PRAZO, R27),
        e(d(6, 8, 2027), "Comprovante de matrícula 2027/2", Tipo.PRAZO, R27),
        e(d(9, 8, 2027), "Início do semestre 2027/2", Tipo.SEMESTRE, R27),
        e(d(9, 8, 2027), d(13, 8, 2027), "Cancelamento de disciplina (Portal do Aluno) 2027/2", Tipo.PRAZO, R27),
        e(d(9, 8, 2027), d(23, 8, 2027), "Trancamento de curso (Portal do Aluno) 2027/2", Tipo.PRAZO, R27),
        e(d(23, 8, 2027), d(27, 8, 2027), "Ajuste de matrícula (Portal do Aluno) 2027/2", Tipo.PRAZO, R27),
        e(d(3, 9, 2027), d(14, 9, 2027), "Pedido do art. 17 (Res. 58/2008) 2027/2", Tipo.PRAZO, R27),
        e(d(6, 9, 2027), "Recesso", Tipo.RECESSO, R27),
        e(d(7, 9, 2027), "Independência", Tipo.FERIADO, R27),
        e(d(8, 9, 2027), "Nossa Senhora da Vitória", Tipo.FERIADO, R27),
        e(d(12, 10, 2027), "Nossa Senhora Aparecida", Tipo.FERIADO, R27),
        e(d(28, 10, 2027), "Dia do Servidor Público", Tipo.FERIADO, R27),
        e(d(2, 11, 2027), "Finados", Tipo.FERIADO, R27),
        e(d(15, 11, 2027), "Proclamação da República", Tipo.FERIADO, R27),
        e(d(20, 11, 2027), "Zumbi e Consciência Negra", Tipo.FERIADO, R27),
        e(d(7, 12, 2027), d(14, 12, 2027), "Avaliação docente 2027/2", Tipo.PRAZO, R27),
        e(d(14, 12, 2027), "Último dia letivo de 2027/2", Tipo.SEMESTRE, R27),
        e(d(15, 12, 2027), d(21, 12, 2027), "Provas finais de 2027/2", Tipo.PROVAS, R27),
        e(d(14, 12, 2027), d(22, 12, 2027), "Acompanhar notas e pedir retificação (2027/2)", Tipo.PRAZO, R27),
        e(d(22, 12, 2027), d(31, 12, 2027), "Recesso acadêmico", Tipo.RECESSO, R27),
        e(d(25, 12, 2027), "Natal", Tipo.FERIADO, R27),
    ).sortedBy { it.inicio }

    // O app troca isto pelo calendario.json baixado do site (ver CalendarioSite); sem ele valem as datas que vêm no app.
    @Volatile private var semestres: Map<String, Pair<LocalDate, LocalDate>> = semestresEmbutidos
    @Volatile var eventos: List<Evento> = embutidos
        private set

    fun usar(novosEventos: List<Evento>, novosSemestres: Map<String, Pair<LocalDate, LocalDate>>) {
        eventos = novosEventos.sortedBy { it.inicio }; semestres = novosSemestres
    }
    fun usarEmbutido() = usar(embutidos, semestresEmbutidos)
    fun semestresEmbutidos() = semestresEmbutidos
    fun embutidos() = embutidos

    fun periodo(semestre: String?): Pair<LocalDate, LocalDate>? = semestre?.let { semestres[it.trim()] }

    /** Eventos que ainda não terminaram, em ordem. */
    fun proximos(hoje: LocalDate, quantos: Int = 8): List<Evento> = eventos.filter { it.fim >= hoje }.take(quantos)

    /** Feriados e recessos que caem entre [inicio] e [fim] (para tirar aulas da grade). */
    fun diasSemAula(inicio: LocalDate, fim: LocalDate): List<Evento> =
        eventos.filter { (it.tipo == Tipo.FERIADO || it.tipo == Tipo.RECESSO) && it.fim >= inicio && it.inicio <= fim }

    /** Pista de cada evento, para dois que se cruzam nunca ficarem um sobre o outro. */
    fun pistas(eventos: List<Evento>): List<Pair<Evento, Int>> {
        val fimDaPista = mutableListOf<LocalDate>()
        return eventos.sortedWith(compareBy<Evento> { it.inicio }.thenByDescending { it.fim }).map { e ->
            val livre = fimDaPista.indexOfFirst { it < e.inicio }
            if (livre >= 0) { fimDaPista[livre] = e.fim; e to livre } else { fimDaPista += e.fim; e to fimDaPista.lastIndex }
        }
    }

    /** Avisos de prazos: no dia anterior ao início e no último dia de cada prazo ou período de provas. Chave única por aviso. */
    fun avisosDoDia(hoje: LocalDate): List<Pair<String, String>> = eventos.filter { it.tipo == Tipo.PRAZO || it.tipo == Tipo.PROVAS || it.tipo == Tipo.SEMESTRE }
        .mapNotNull { ev ->
            when {
                ChronoUnit.DAYS.between(hoje, ev.inicio) == 1L -> "cal-${ev.inicio}-${ev.nome}-ini" to "Amanhã: ${ev.nome}"
                ev.fim != ev.inicio && hoje == ev.fim && ev.tipo == Tipo.PRAZO -> "cal-${ev.fim}-${ev.nome}-fim" to "Último dia: ${ev.nome}"
                else -> null
            }
        }
}
