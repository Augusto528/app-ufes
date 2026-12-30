package br.ufes.appufes.dominio

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class EstadoAula(val rotulo: String) {
    PREVISTA("Prevista"),
    REALIZADA("Realizada"),
    NAO_ACONTECEU("Não aconteceu"),
    CANCELADA("Cancelada"),
}

enum class Chamada(val rotulo: String) { SIM("Houve chamada"), NAO("Sem chamada"), NAO_SEI("Não sei") }

data class AulaFrequencia(
    val data: LocalDate,
    val fim: LocalTime,
    /** Quantas faltas (horas-aula) este encontro vale. */
    val unidades: Int,
    val estado: EstadoAula,
    val participei: Boolean?,
    val chamada: Chamada?,
    /** Correção manual: true/false força a falta registrada; nulo = calcular. */
    val faltaManual: Boolean?,
)

enum class SituacaoFrequencia(val rotulo: String) {
    OK("Dentro do limite"),
    ATENCAO("Atenção"),
    CRITICO("Crítico: mais uma falta reprova"),
    REPROVADO("Limite de faltas excedido"),
}

data class ResultadoFrequencia(
    val aulasPrevistas: Int,
    val aulasRealizadas: Int,
    val participei: Int,
    /** Ausências físicas em aulas realizadas (com ou sem chamada). */
    val ausencias: Int,
    /** Faltas efetivamente registradas, em unidades (horas-aula). */
    val faltasRegistradas: Int,
    /** Ausências em que você não sabe se houve chamada; contadas à parte, no pior caso. */
    val faltasIncertas: Int,
    val limite: Int,
    /** limite − registradas − incertas (pior caso). */
    val faltasRestantes: Int,
    /** Frequência sobre a carga horária: (CH − faltas registradas) / CH. */
    val frequencia: Double,
    val pendentesDeRegistro: Int,
    /** Horas de aula já passadas em que você não marcou falta (aula passada sem registro conta como presença). */
    val horasPresente: Int,
    /** Quantos encontros futuros ainda pode faltar sem passar do limite. */
    val podeFaltarEncontros: Int,
    val situacao: SituacaoFrequencia,
)

object MotorFrequencia {
    /** A partir de quanto do limite usado acende o alerta (mesmo critério da planilha: 80%). */
    const val LIMIAR_ATENCAO = 0.8

    fun faltaRegistrada(a: AulaFrequencia): Boolean =
        a.faltaManual ?: (a.estado == EstadoAula.REALIZADA && a.participei == false && a.chamada == Chamada.SIM)

    private fun faltaIncerta(a: AulaFrequencia): Boolean =
        a.faltaManual == null && a.estado == EstadoAula.REALIZADA && a.participei == false && (a.chamada == null || a.chamada == Chamada.NAO_SEI)

    fun calcular(aulas: List<AulaFrequencia>, cargaHoraria: Int, limite: Int, agora: LocalDateTime, limiarAtencao: Double = LIMIAR_ATENCAO): ResultadoFrequencia {
        val validas = aulas.filter { it.estado != EstadoAula.CANCELADA }
        val realizadas = validas.filter { it.estado == EstadoAula.REALIZADA }
        val registradas = validas.filter(::faltaRegistrada).sumOf { it.unidades }
        val incertas = validas.filter(::faltaIncerta).sumOf { it.unidades }
        val restantes = limite - registradas - incertas
        val base = if (cargaHoraria > 0) cargaHoraria else realizadas.sumOf { it.unidades }
        val frequencia = if (base == 0) 1.0 else ((base - registradas).coerceAtLeast(0)).toDouble() / base

        val passou = { a: AulaFrequencia -> LocalDateTime.of(a.data, a.fim) <= agora }
        val pendentes = validas.count { it.estado == EstadoAula.PREVISTA && passou(it) }
        val futuras = validas.filter { it.estado == EstadoAula.PREVISTA && !passou(it) }.sortedBy { it.data }
        var folga = restantes
        var podeFaltar = 0
        for (a in futuras) {
            if (a.unidades > folga) break
            folga -= a.unidades
            podeFaltar++
        }
        val proximaUnidade = futuras.firstOrNull()?.unidades ?: 1
        val situacao = when {
            // Sem limite conhecido (CH 0) uma falta não reprova.
            limite > 0 && registradas > limite -> SituacaoFrequencia.REPROVADO
            // Sem limite conhecido (CH 0) não há como estar crítico.
            limite > 0 && restantes < proximaUnidade -> SituacaoFrequencia.CRITICO
            limite > 0 && (registradas + incertas) >= limite * limiarAtencao -> SituacaoFrequencia.ATENCAO
            else -> SituacaoFrequencia.OK
        }
        return ResultadoFrequencia(
            aulasPrevistas = validas.size,
            aulasRealizadas = realizadas.size,
            participei = realizadas.count { it.participei == true },
            ausencias = realizadas.count { it.participei == false },
            faltasRegistradas = registradas,
            faltasIncertas = incertas,
            limite = limite,
            faltasRestantes = restantes,
            frequencia = frequencia,
            pendentesDeRegistro = pendentes,
            horasPresente = validas.filter {
                (it.estado == EstadoAula.REALIZADA || (it.estado == EstadoAula.PREVISTA && passou(it))) && !faltaRegistrada(it) && !faltaIncerta(it)
            }.sumOf { it.unidades },
            podeFaltarEncontros = podeFaltar,
            situacao = situacao,
        )
    }

    data class HorarioSemanal(val id: Long, val dia: DayOfWeek, val vigenciaInicio: LocalDate, val vigenciaFim: LocalDate)
    data class Bloqueio(val inicio: LocalDate, val fim: LocalDate)

    /** Datas de cada horário dentro da vigência, pulando feriados e recessos. Não marca nada como realizado. */
    fun datasPrevistas(h: HorarioSemanal, bloqueios: List<Bloqueio>): List<LocalDate> =
        generateSequence(h.vigenciaInicio) { it.plusDays(1) }
            .takeWhile { it <= h.vigenciaFim }
            .filter { it.dayOfWeek == h.dia }
            .filter { d -> bloqueios.none { d >= it.inicio && d <= it.fim } }
            .toList()
}
