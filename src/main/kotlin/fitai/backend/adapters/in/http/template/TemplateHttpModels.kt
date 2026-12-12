package fitai.backend.adapters.`in`.http.template

import fitai.backend.core.domain.model.template.TemplateExercise
import fitai.backend.core.domain.model.template.WorkoutTemplate
import com.fasterxml.jackson.annotation.JsonInclude
import java.time.LocalDate
import java.util.UUID

data class TemplateRequest(val title: String, val exercises: List<TemplateExercise> = emptyList())
data class TemplateResponse(val id: UUID, val programId: UUID, val title: String, val exercises: List<TemplateExercise>)
data class TemplatePreviewResponse(val date: LocalDate,
    @get:JsonInclude(JsonInclude.Include.ALWAYS) val recommendedTemplateId: UUID?, val templates: List<TemplateResponse>)
internal fun WorkoutTemplate.toHttp() = TemplateResponse(id, programId, title, exercises)

data class ProgramScheduleRequest(val weekdays: List<Int> = emptyList(), val templateIds: List<UUID> = emptyList())
