package br.ufes.appufes.data

import androidx.room.TypeConverter
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class Conversores {
    @TypeConverter fun deData(v: LocalDate?): String? = v?.toString()
    @TypeConverter fun paraData(v: String?): LocalDate? = v?.let(LocalDate::parse)

    // Texto em vez de REAL: notas não podem sofrer erro de arredondamento binário.
    @TypeConverter fun deDecimal(v: BigDecimal?): String? = v?.toPlainString()
    @TypeConverter fun paraDecimal(v: String?): BigDecimal? = v?.let(::BigDecimal)

    @TypeConverter fun deSituacao(v: SituacaoDisciplina): String = v.name
    @TypeConverter fun paraSituacao(v: String): SituacaoDisciplina = SituacaoDisciplina.valueOf(v)

    @TypeConverter fun deHora(v: LocalTime?): String? = v?.toString()
    @TypeConverter fun paraHora(v: String?): LocalTime? = v?.let(LocalTime::parse)

    @TypeConverter fun deDia(v: DayOfWeek): Int = v.value
    @TypeConverter fun paraDia(v: Int): DayOfWeek = DayOfWeek.of(v)
}
