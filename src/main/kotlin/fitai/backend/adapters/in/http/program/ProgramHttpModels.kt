package fitai.backend.adapters.`in`.http.program

import fitai.backend.core.application.queries.program.ProgramView
import fitai.backend.core.domain.model.program.ProgramStatus
import fitai.backend.core.domain.model.program.ProgramPhase
import fitai.backend.core.domain.model.program.WorkoutCounts
import fitai.backend.core.domain.model.program.ProgramChange
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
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
    val counts: WorkoutCounts, val schedule: fitai.backend.core.domain.model.program.ProgramSchedule,
    @field:Schema(description = "Immutable MCP provider, omitted if unknown") val createdBy: String?,
    val createdAt: Instant?,
    @field:Schema(description = "Only for lists filtered by created_by", maxLength = 200)
    val originalPromptPreview: String?,
    @field:Schema(description = "Only on detail") val originalPrompt: String?,
    @field:Schema(description = "Only on detail, newest first") val changes: List<ProgramChange>?)

internal fun ProgramView.toHttp() = ProgramResponse(id, title, startDate, durationWeeks, phases, status,
    currentWeek, currentPhase, counts, schedule, createdBy, createdAt, originalPromptPreview, originalPrompt, changes)
