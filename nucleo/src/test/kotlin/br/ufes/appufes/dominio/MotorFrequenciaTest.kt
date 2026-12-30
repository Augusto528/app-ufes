package br.ufes.appufes.dominio

import br.ufes.appufes.dominio.EstadoAula.CANCELADA
import br.ufes.appufes.dominio.EstadoAula.NAO_ACONTECEU
import br.ufes.appufes.dominio.EstadoAula.PREVISTA
import br.ufes.appufes.dominio.EstadoAula.REALIZADA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class MotorFrequenciaTest {
    private val hoje = LocalDate.of(2026, 9, 15)
    private val agora = LocalDateTime.of(hoje, LocalTime.of(12, 0))
    private fun aula(
        dia: Int, estado: EstadoAula, participei: Boolean? = null, chamada: Chamada? = null,
        unidades: Int = 2, manual: Boolean? = null,
    ) = AulaFrequencia(LocalDate.of(2026, 9, dia), LocalTime.of(10, 0), unidades, estado, participei, chamada, manual)

    @Test fun osCincoCasosDoEnunciado() {
        val f = MotorFrequencia::faltaRegistrada
        assertFalse("fui e houve chamada", f(aula(1, REALIZADA, true, Chamada.SIM)))
        assertFalse("fui e não houve chamada", f(aula(1, REALIZADA, true, Chamada.NAO)))
        assertTrue("faltei e houve chamada", f(aula(1, REALIZADA, false, Chamada.SIM)))
        assertFalse("faltei e não houve chamada", f(aula(1, REALIZADA, false, Chamada.NAO)))
        assertFalse("não houve aula", f(aula(1, NAO_ACONTECEU)))
    }

    @Test fun aulaPrevistaNaoContaComoRealizada() {
        val r = MotorFrequencia.calcular(listOf(aula(1, PREVISTA), aula(3, PREVISTA)), 60, 15, agora)
        assertEquals(0, r.aulasRealizadas)
        assertEquals(2, r.pendentesDeRegistro)
        assertEquals(0, r.faltasRegistradas)
    }

    @Test fun ausenciaSemChamadaNaoViraFaltaMasContaComoAusencia() {
        val r = MotorFrequencia.calcular(listOf(aula(1, REALIZADA, false, Chamada.NAO), aula(3, REALIZADA, false, Chamada.SIM)), 60, 15, agora)
        assertEquals(2, r.ausencias)
        assertEquals(2, r.faltasRegistradas)
        assertEquals(13, r.faltasRestantes)
    }

    @Test fun naoSeiEntraNoPiorCasoSeparado() {
        val r = MotorFrequencia.calcular(listOf(aula(1, REALIZADA, false, Chamada.NAO_SEI)), 60, 15, agora)
        assertEquals(0, r.faltasRegistradas)
        assertEquals(2, r.faltasIncertas)
        assertEquals(13, r.faltasRestantes)
    }

    @Test fun correcaoManualPrevalece() {
        val r = MotorFrequencia.calcular(
            listOf(aula(1, REALIZADA, false, Chamada.NAO, manual = true), aula(3, REALIZADA, false, Chamada.SIM, manual = false)), 60, 15, agora,
        )
        assertEquals(2, r.faltasRegistradas)
    }

    @Test fun unidadesPorEncontroNaoSaoUmaFaltaSo() {
        val r = MotorFrequencia.calcular(listOf(aula(1, REALIZADA, false, Chamada.SIM, unidades = 3)), 60, 15, agora)
        assertEquals(3, r.faltasRegistradas)
        assertEquals(0.95, r.frequencia, 1e-9)
    }

    @Test fun canceladaENaoAconteceuNaoContam() {
        val r = MotorFrequencia.calcular(listOf(aula(1, CANCELADA), aula(3, NAO_ACONTECEU)), 60, 15, agora)
        assertEquals(1, r.aulasPrevistas)
        assertEquals(0, r.aulasRealizadas)
        assertEquals(0, r.pendentesDeRegistro)
    }

    @Test fun podeFaltarMaisContaEncontrosFuturos() {
        val futuras = (16..30).map { aula(it, PREVISTA) }
        val r = MotorFrequencia.calcular(listOf(aula(1, REALIZADA, false, Chamada.SIM)) + futuras, 60, 7, agora)
        assertEquals(5, r.faltasRestantes)
        assertEquals(2, r.podeFaltarEncontros)
        assertEquals(SituacaoFrequencia.OK, r.situacao)
    }

    @Test fun situacoes() {
        val futura = aula(20, PREVISTA)
        fun sit(faltas: Int, limite: Int) = MotorFrequencia.calcular(
            List(faltas) { aula(1, REALIZADA, false, Chamada.SIM, unidades = 1) } + futura, 60, limite, agora,
        ).situacao
        assertEquals(SituacaoFrequencia.OK, sit(5, 15))
        assertEquals(SituacaoFrequencia.ATENCAO, sit(12, 15))
        assertEquals(SituacaoFrequencia.CRITICO, sit(14, 15))
        assertEquals(SituacaoFrequencia.REPROVADO, sit(16, 15))
    }

    @Test fun geracaoPulaFeriadoERespeitaVigencia() {
        val h = MotorFrequencia.HorarioSemanal(1, DayOfWeek.MONDAY, LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 30))
        val datas = MotorFrequencia.datasPrevistas(h, listOf(MotorFrequencia.Bloqueio(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 7))))
        assertEquals(listOf(31 to 8, 14 to 9, 21 to 9, 28 to 9), datas.map { it.dayOfMonth to it.monthValue })
    }

    @Test fun soMarcarAFaltaAulaPassadaSemMarcacaoEhPresenca() {
        // Três aulas de 2 h já passadas, uma marcada "Faltei" (faltaManual); uma futura; uma que não houve.
        val aulas = listOf(
            aula(1, PREVISTA), aula(8, REALIZADA, participei = false, manual = true), aula(10, PREVISTA),
            aula(12, NAO_ACONTECEU), aula(22, PREVISTA),
        )
        val r = MotorFrequencia.calcular(aulas, 60, 15, agora)
        assertEquals(2, r.faltasRegistradas)
        assertEquals(4, r.horasPresente)
        assertEquals(13, r.faltasRestantes)
    }

    @Test fun semCargaHorariaNaoFicaCritico() {
        val r = MotorFrequencia.calcular(listOf(aula(20, PREVISTA)), 0, 0, agora)
        assertEquals(SituacaoFrequencia.OK, r.situacao)
    }

    @Test fun alertaDeFaltasUsaOLimiarEscolhido() {
        // Limite 10 h, 6 h de falta: com alerta em 80% está OK; em 60% pede atenção.
        val aulas = listOf(aula(1, REALIZADA, false, Chamada.SIM, unidades = 6), aula(20, PREVISTA))
        assertEquals(SituacaoFrequencia.OK, MotorFrequencia.calcular(aulas, 40, 10, agora).situacao)
        assertEquals(SituacaoFrequencia.ATENCAO, MotorFrequencia.calcular(aulas, 40, 10, agora, 0.6).situacao)
    }

    @Test fun semCargaHorariaUmaFaltaNaoReprova() {
        val r = MotorFrequencia.calcular(listOf(aula(1, REALIZADA, false, Chamada.SIM)), 0, 0, agora)
        assertEquals(SituacaoFrequencia.OK, r.situacao)
    }
}
