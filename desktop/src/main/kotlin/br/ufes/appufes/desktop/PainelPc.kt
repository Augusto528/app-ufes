package br.ufes.appufes.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import br.ufes.appufes.data.Aula
import br.ufes.appufes.data.Avaliacao
import br.ufes.appufes.data.Disciplina
import br.ufes.appufes.data.Semestre
import br.ufes.appufes.data.configNotas
import br.ufes.appufes.dominio.MotorCR
import br.ufes.appufes.dominio.MotorFrequencia
import br.ufes.appufes.dominio.MotorNotas
import br.ufes.appufes.dominio.ResultadoFrequencia
import br.ufes.appufes.dominio.ResultadoNotas
import br.ufes.appufes.ui.telas.Aviso
import br.ufes.appufes.ui.telas.NumerosSemestre
import br.ufes.appufes.ui.telas.avisosDeHoje
import br.ufes.appufes.ui.telas.tentativaCr
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.LocalDateTime

/** Dados do semestre escolhido, usados ao mesmo tempo pela lateral (números e sininho) e pela tela Matérias. */
class PainelPc(
    val semestres: List<Semestre>, val semestre: Semestre?, val todas: List<Disciplina>, val ativas: List<Disciplina>,
    val avaliacoes: List<Avaliacao>, val aulas: List<Aula>, val resultados: Map<Long, ResultadoNotas>, val frequencias: Map<Long, ResultadoFrequencia?>,
    val tentativas: List<MotorCR.Tentativa>, val numeros: NumerosSemestre, val estudo: List<Pair<String, Int>>, val agora: LocalDateTime,
) {
    fun avisos(abrirMateria: (Long) -> Unit, abrir: (String) -> Unit): List<Aviso> =
        if (semestre?.atual != true) emptyList() else buildList {
            br.ufes.appufes.dominio.AvisosPrazos.prazos(agora.toLocalDate()).forEach { add(Aviso(it.quando, it.titulo, it.texto) { abrir("curso") }) }
            addAll(avisosDeHoje(ativas, aulas, avaliacoes, estudo, agora, abrirMateria, abrir))
            if (semestreTerminando(semestre) && ativas.isNotEmpty()) add(Aviso("fim do\nperíodo", "Resumo de ${semestre.nome}", "Médias, faltas e a evolução do CR") { abrir("resumo") })
        }
}

@Composable
fun painelPc(banco: BancoPc, escolhido: Long?): PainelPc {
    val semestres by remember(banco) { banco.semestres().todos() }.collectAsState(initial = emptyList())
    val todas by remember(banco) { banco.disciplinas().observarTodas() }.collectAsState(initial = emptyList())
    val sem = semestres.firstOrNull { it.id == escolhido } ?: semestres.firstOrNull { it.atual } ?: semestres.firstOrNull()
    val avaliacoes by remember(banco, sem?.id) { sem?.id?.let { banco.avaliacoes().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val aulas by remember(banco, sem?.id) { sem?.id?.let { banco.frequencia().aulasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val categorias by remember(banco, sem?.id) { sem?.id?.let { banco.categorias().doSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val extras by remember(banco, sem?.id) { sem?.id?.let { banco.categorias().extrasDoSemestre(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    var estudo by remember(banco) { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    LaunchedEffect(banco, avaliacoes) {
        val hoje = LocalDate.now()
        estudo = runCatching { EstudoPc.plano(banco, hoje).blocos.filter { it.dia == hoje }.map { it.materia to it.horas } }.getOrDefault(emptyList())
    }
    val agora = LocalDateTime.now()
    val tentativas = todas.mapNotNull(::tentativaCr)
    val ativas = todas.filter { it.semestreId == sem?.id && !it.arquivada }.sortedWith(compareBy({ it.optativa }, { it.nome }))
    val resultados = ativas.associate { d -> d.id to MotorNotas.calcular(avaliacoes.filter { it.disciplinaId == d.id }.map { it.item() }, d.regra, config = configNotas(d, categorias, extras)) }
    val frequencias = ativas.associate { d ->
        val dela = aulas.filter { it.disciplinaId == d.id }
        d.id to if (dela.isEmpty()) null else MotorFrequencia.calcular(dela.map { it.info() }, d.cargaHoraria, d.limiteFaltasEfetivo, agora, 0.8)
    }
    return PainelPc(semestres, sem, todas, ativas, avaliacoes, aulas, resultados, frequencias, tentativas,
        NumerosSemestre.de(ativas, resultados, frequencias, avaliacoes, aulas, tentativas, agora.toLocalDate()), estudo, agora)
}
