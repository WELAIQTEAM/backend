package fitai.backend.core.domain.model.program

import fitai.backend.shared.domain.DomainResult
import java.time.LocalDate
import java.util.UUID

class ProgramSchedule private constructor(days: List<Int>, cycle: List<UUID>) {
    val weekdays: List<Int> = java.util.List.copyOf(days)
    val templateIds: List<UUID> = java.util.List.copyOf(cycle)

    companion object {
        val empty = ProgramSchedule(emptyList(), emptyList())

        internal fun create(days: List<Int>, cycle: List<UUID>): DomainResult<ProgramSchedule> {
            if (days.isEmpty() || days.any { it !in 1..7 } || days.distinct().size != days.size ||
                cycle.isEmpty()) {
                return DomainResult.failure("program.schedule.invalid", "Provide distinct ISO weekdays and a non-empty template cycle")
            }
            return DomainResult.success(ProgramSchedule(days.sorted(), cycle))
        }
    }

    fun recommended(start: LocalDate?, date: LocalDate): UUID? {
        if (start == null) return null
        val days = date.toEpochDay() - start.toEpochDay()
        if (days < 0 || date.dayOfWeek.value !in weekdays || templateIds.isEmpty()) return null
        val fullWeeks = days / 7
        val remainder = (0 until (days % 7)).count { start.plusDays(it).dayOfWeek.value in weekdays }
        return templateIds[((fullWeeks * weekdays.size + remainder) % templateIds.size).toInt()]
    }
}
