package fitai.backend.adapters.`in`.http.program

import fitai.backend.core.application.queries.program.ProgramView
import fitai.backend.core.domain.model.program.ProgramStatus
import fitai.backend.core.domain.model.program.ProgramPhase
import fitai.backend.core.domain.model.program.WorkoutCounts
import java.time.LocalDate
import java.util.UUID

data class CreateProgramRequest(val title: String, val durationWeeks: Int,
    val phases: List<ProgramPhase>? = null) {
    fun phasePlan() = phases ?: listOf(ProgramPhase(title, durationWeeks))
}
data class ReplaceProgramRequest(val replacementProgramId: UUID)
data class ReplacementResponse(val oldProgramId: UUID, val newProgramId: UUID)
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
data class ProgramResponse(val id: UUID, val title: String, val startDate: LocalDate?, val durationWeeks: Int,
    val phases: List<ProgramPhase>, val status: ProgramStatus, val currentWeek: Int?, val currentPhase: Int?,
    val counts: WorkoutCounts, val closedAtMs: Long?, val closureReason: String?, val replacedByProgramId: UUID?, val schedule: fitai.backend.core.domain.model.program.ProgramSchedule)

internal fun ProgramView.toHttp() = ProgramResponse(id, title, startDate, durationWeeks, phases, status,
    currentWeek, currentPhase, counts, closedAt?.toEpochMilli(), closureReason, replacedByProgramId, schedule)
