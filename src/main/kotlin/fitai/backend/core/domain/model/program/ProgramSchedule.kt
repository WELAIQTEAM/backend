package fitai.backend.core.domain.model.program

import java.time.LocalDate
import java.util.UUID

data class ProgramSchedule(val weekdays: List<Int> = emptyList(), val templateIds: List<UUID> = emptyList()) {
    fun recommended(start: LocalDate?, weeks: Int, date: LocalDate): UUID? {
        if (start == null) return null
        val days = date.toEpochDay() - start.toEpochDay()
        if (days !in 0 until weeks * 7L || date.dayOfWeek.value !in weekdays || templateIds.isEmpty()) return null
        val fullWeeks = days / 7
        val remainder = (0 until (days % 7)).count { start.plusDays(it).dayOfWeek.value in weekdays }
        return templateIds[((fullWeeks * weekdays.size + remainder) % templateIds.size).toInt()]
    }
}
