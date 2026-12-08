package fitai.backend.core.application.queries.template

import fitai.backend.core.domain.model.template.WorkoutTemplate
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import java.util.UUID

data class GetWorkoutTemplateQuery(val userId: String, val programId: UUID, val templateId: UUID)

@Service
class GetWorkoutTemplateQueryHandler(private val templateRepository: TemplateRepository) {
    fun handle(query: GetWorkoutTemplateQuery): DomainResult<WorkoutTemplate> {
        val template = templateRepository.find(query.userId, query.templateId)
        return if (template?.programId == query.programId) DomainResult.success(template)
        else DomainResult.failure("template.not_found", "Workout template was not found")
    }
}
