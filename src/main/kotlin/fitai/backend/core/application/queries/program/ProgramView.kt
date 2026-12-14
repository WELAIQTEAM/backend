package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ProgramView(val id: UUID, val title: String, val startDate: LocalDate?, val durationWeeks: Int,
    val phases: List<ProgramPhase>, val status: ProgramStatus, val currentWeek: Int?, val currentPhase: Int?,
    val counts: WorkoutCounts, val schedule: fitai.backend.core.domain.model.program.ProgramSchedule,
    val createdBy: String?, val createdAt: java.time.Instant?,
    val originalPromptPreview: String? = null, val originalPrompt: String? = null,
    val changes: List<ProgramChange>? = null)

internal fun ProgramRepository.view(program: TrainingProgram, today: LocalDate): ProgramView =
    program.view(today, counts(program.id))

internal fun TrainingProgram.view(today: LocalDate, counts: WorkoutCounts): ProgramView {
    val status = status()
    val week = if (status == ProgramStatus.ACTIVE && startDate != null) (ChronoUnit.DAYS.between(startDate, today) / 7 + 1)
        .takeIf { it <= durationWeeks }?.toInt() else null
    var endWeek = 0
    val phase = week?.let { number -> phases.indexOfFirst {
        endWeek += it.durationWeeks
        number <= endWeek
    } + 1 }
    return ProgramView(id, title, startDate, durationWeeks, phases,
        status, week, phase, counts, schedule, createdBy, createdAt)
}
