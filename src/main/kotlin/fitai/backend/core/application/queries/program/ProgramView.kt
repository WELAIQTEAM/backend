package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.Instant
import java.util.UUID

data class ProgramView(val id: UUID, val title: String, val startDate: LocalDate?, val durationWeeks: Int,
    val phases: List<ProgramPhase>, val status: ProgramStatus, val currentWeek: Int?, val currentPhase: Int?,
    val counts: WorkoutCounts, val closedAt: Instant?, val closureReason: String?, val replacedByProgramId: UUID?, val schedule: fitai.backend.core.domain.model.program.ProgramSchedule)

internal fun ProgramRepository.view(program: TrainingProgram, today: LocalDate): ProgramView {
    val status = program.status()
    val week = if (status == ProgramStatus.ACTIVE && program.startDate != null) (ChronoUnit.DAYS.between(program.startDate, today) / 7 + 1)
        .takeIf { it <= program.durationWeeks }?.toInt() else null
    var endWeek = 0
    val phase = week?.let { number -> program.phases.indexOfFirst {
        endWeek += it.durationWeeks
        number <= endWeek
    } + 1 }
    return ProgramView(program.id, program.title, program.startDate, program.durationWeeks, program.phases,
        status, week, phase, counts(program.id), program.closedAt, program.closureReason,
        if (program.closureReason == "replaced") replacedBy(program.id) else null, program.schedule)
}
